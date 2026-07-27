#!/usr/bin/env node
// Seeds a demo tenant against a running docker-compose stack — per roadmap_text.txt Phase 6.5:
// "Write a seed script that bootstraps a demo tenant (tenant_demo) with 10 employees, 3 IT
// staff, 20 tickets in various states." This was never implemented; this script is that piece.
//
// Usage: node scripts/seed-demo-tenant.mjs
// Requires: the full docker-compose stack up (api-gateway healthy) and no existing tenant
// named "Demo" (schema tenant_demo) — this is NOT idempotent, run it once against a clean DB.

import { execSync } from 'node:child_process';

const GATEWAY = 'http://localhost:8080/api';
const MAILHOG = 'http://localhost:8025/api/v2';

const SUPER_ADMIN_EMAIL = 'superadmin@techdesk.io';
const SUPER_ADMIN_PASSWORD = 'DevSuperAdmin123!';
const TENANT_IDENTIFIER = 'demo'; // resolves to schema tenant_demo (TenantInterceptor's fallback)
const COMPANY_NAME = 'Demo'; // TenantService.generateSchemaName("Demo") -> tenant_demo

// Fixed system role IDs seeded identically in every tenant by V13__seed_default_roles_permissions.sql
const ROLES = {
  SUPER_ADMIN: '00000000-0000-0000-0000-000000000001',
  COMPANY_ADMIN: '00000000-0000-0000-0000-000000000002',
  IT_MANAGER: '00000000-0000-0000-0000-000000000003',
  IT_STAFF: '00000000-0000-0000-0000-000000000004',
  EMPLOYEE: '00000000-0000-0000-0000-000000000005',
};

const DEMO_PASSWORD = 'DemoPass123!';

function log(msg) { console.log(`[seed] ${msg}`); }
function sleep(ms) { return new Promise((r) => setTimeout(r, ms)); }

async function req(method, path, { token, body, tenant } = {}) {
  const headers = { 'Content-Type': 'application/json' };
  if (token) headers.Authorization = `Bearer ${token}`;
  if (tenant) headers['X-Tenant-ID'] = tenant;

  let retries500 = 0;
  let retriesNetwork = 0;
  for (;;) {
    let res;
    try {
      res = await fetch(`${GATEWAY}${path}`, {
        method,
        headers,
        body: body !== undefined ? JSON.stringify(body) : undefined,
      });
    } catch (err) {
      // Raw connection failure (reset/refused) — same transient-infra class as the stale-Eureka
      // 500s below, just surfacing as a fetch() rejection instead of an HTTP response at all.
      if (retriesNetwork < 5) {
        retriesNetwork++;
        log(`  (network error on ${method} ${path} (${err.message}), retry ${retriesNetwork}/5 in 10s...)`);
        await sleep(10000);
        continue;
      }
      throw err;
    }

    const text = await res.text();
    let data;
    try { data = text ? JSON.parse(text) : null; } catch { data = text; }

    // Auth endpoints are rate-limited (RATE_LIMIT_AUTH_IP=10/min, Phase 6.4) — this script
    // fires far more than that in a burst, so back off and retry rather than guessing timing.
    if (res.status === 429) {
      const wait = (data && data.retryAfterSeconds ? data.retryAfterSeconds : 61) * 1000 + 500;
      log(`  (rate limited on ${method} ${path}, waiting ${Math.round(wait / 1000)}s...)`);
      await sleep(wait);
      continue;
    }

    // Transient infra flakiness: in a long-lived local docker-compose stack that's been
    // rebuilt/restarted many times, the gateway's Eureka client cache can briefly route to a
    // stale/dead container hostname (surfaces as a bare 500 with no detail). This clears up
    // within Eureka's normal eviction window — retry a few times with a short wait rather than
    // failing the whole run over what is not an application bug.
    if (res.status === 500 && retries500 < 5) {
      retries500++;
      log(`  (transient 500 on ${method} ${path}, retry ${retries500}/5 in 10s...)`);
      await sleep(10000);
      continue;
    }

    if (!res.ok) {
      const err = new Error(`${method} ${path} -> ${res.status}: ${JSON.stringify(data)}`);
      err.status = res.status;
      err.data = data;
      throw err;
    }
    return data;
  }
}

// --- MailHog helpers: pull the temp password / invite token out of captured emails ---

async function waitForEmailTo(recipient, { timeoutMs = 15000 } = {}) {
  const deadline = Date.now() + timeoutMs;
  while (Date.now() < deadline) {
    const res = await fetch(`${MAILHOG}/messages?limit=50`);
    const data = await res.json();
    const match = (data.items || []).find((m) =>
      (m.To || []).some((t) => `${t.Mailbox}@${t.Domain}`.toLowerCase() === recipient.toLowerCase())
    );
    if (match) return match.Content.Body;
    await sleep(500);
  }
  throw new Error(`Timed out waiting for an email to ${recipient}`);
}

function extractTempPassword(body) {
  // EmailService's welcome-email body: "...temporary password: <pw>\n..." — match the actual
  // line format used by TenantService's EmailService.buildWelcomeEmailBody.
  const match = body.match(/[Tt]emporary [Pp]assword:?\s*([^\r\n]+)/);
  if (!match) throw new Error(`Could not find a temporary password in email body:\n${body}`);
  return match[1].trim();
}

// --- Wait for the gateway to be reachable (in case this runs right after `docker compose up`) ---

async function waitForGateway() {
  for (let i = 0; i < 60; i++) {
    try {
      const res = await fetch('http://localhost:8080/actuator/health');
      if (res.ok) return;
    } catch { /* not up yet */ }
    await sleep(2000);
  }
  throw new Error('api-gateway never became healthy at http://localhost:8080');
}

async function main() {
  log('Waiting for api-gateway...');
  await waitForGateway();

  // 1. Super Admin logs in, creates the tenant.
  log('Logging in as Super Admin...');
  const superLogin = await req('POST', '/auth/login', {
    body: { email: SUPER_ADMIN_EMAIL, password: SUPER_ADMIN_PASSWORD },
  });
  const superToken = superLogin.accessToken;

  log(`Creating tenant "${COMPANY_NAME}" (schema tenant_${TENANT_IDENTIFIER})...`);
  await req('POST', '/tenants', {
    token: superToken,
    body: {
      companyName: COMPANY_NAME,
      plan: 'PREMIUM',
      adminEmail: 'admin@demo.techdesk.io',
      adminFirstName: 'Dana',
      adminLastName: 'Admin',
    },
  });

  // 2. Company Admin's temp password arrives via MailHog — log in, clear the forced-change flag.
  log('Waiting for the welcome email in MailHog...');
  const welcomeBody = await waitForEmailTo('admin@demo.techdesk.io');
  const tempPassword = extractTempPassword(welcomeBody);
  log('Got temporary password, logging in as Company Admin...');

  const adminFirstLogin = await req('POST', '/auth/login', {
    body: { email: 'admin@demo.techdesk.io', password: tempPassword },
    tenant: TENANT_IDENTIFIER,
  });

  log('Clearing forced password change...');
  // Needs the X-Tenant-ID header too, not just the tenantIdentifier body field — the
  // authenticate() call inside AuthService.changeTempPassword runs before the body's
  // tenantIdentifier is used for anything, and depends on TenantInterceptor having already
  // set TenantContextHolder from the header.
  const adminAuth = await req('POST', '/auth/change-temp-password', {
    tenant: TENANT_IDENTIFIER,
    body: {
      email: 'admin@demo.techdesk.io',
      currentPassword: tempPassword,
      newPassword: DEMO_PASSWORD,
      tenantIdentifier: TENANT_IDENTIFIER,
    },
  });
  const adminToken = adminAuth.accessToken;
  const call = (method, path, opts = {}) => req(method, path, { ...opts, token: adminToken, tenant: TENANT_IDENTIFIER });

  // 3. Departments
  log('Creating departments...');
  const departments = {};
  for (const name of ['Engineering', 'Sales', 'Finance', 'Operations']) {
    const d = await call('POST', '/departments', { body: { name } });
    departments[name] = d.id;
  }

  // 4. Ticket categories + priority rules
  log('Creating ticket categories and priority rules...');
  const categories = {};
  const categorySpecs = [
    { name: 'Network', description: 'Connectivity, VPN, and network hardware issues', requiredSkill: 'networking' },
    { name: 'Hardware', description: 'Laptops, monitors, and peripheral failures', requiredSkill: 'hardware' },
    { name: 'Software', description: 'Application errors, installs, and licensing', requiredSkill: 'software' },
    { name: 'Security', description: 'Security incidents and access requests', requiredSkill: 'security' },
  ];
  for (const spec of categorySpecs) {
    const c = await call('POST', '/ticket-categories', { body: spec });
    categories[spec.name] = c.id;
  }

  const priorityRuleSpecs = [
    { category: 'Security', keywords: 'breach,ransomware,hack,compromised', resultPriority: 'CRITICAL', weight: 30 },
    { category: 'Network', keywords: 'outage,down,unreachable', resultPriority: 'HIGH', weight: 20 },
    { category: 'Hardware', keywords: 'broken,not working,dead', resultPriority: 'MEDIUM', weight: 10 },
    { category: 'Software', keywords: '', resultPriority: 'LOW', weight: 5 },
  ];
  for (const rule of priorityRuleSpecs) {
    await call('POST', `/ticket-categories/${categories[rule.category]}/priority-rules`, {
      body: { keywords: rule.keywords, resultPriority: rule.resultPriority, weight: rule.weight },
    });
  }

  // 5. SLA policies — one per category x priority
  log('Creating SLA policies...');
  const SLA_HOURS = {
    CRITICAL: { response: 1, resolution: 4 },
    HIGH: { response: 2, resolution: 8 },
    MEDIUM: { response: 4, resolution: 24 },
    LOW: { response: 8, resolution: 72 },
  };
  for (const categoryId of Object.values(categories)) {
    for (const [priority, hours] of Object.entries(SLA_HOURS)) {
      await call('POST', '/sla/policies', {
        body: { categoryId, priority, responseTimeHours: hours.response, resolutionTimeHours: hours.resolution },
      });
    }
  }

  // 6. Assets — categories LAPTOP/MONITOR/KEYBOARD/MOUSE/etc. are already seeded by V31 for
  // every new tenant, no need to create them.
  log('Creating assets...');
  const assetSpecs = [
    { assetTag: 'AST-DEMO-001', name: 'Dell Latitude 5440', category: 'LAPTOP' },
    { assetTag: 'AST-DEMO-002', name: 'Dell Latitude 5440', category: 'LAPTOP' },
    { assetTag: 'AST-DEMO-003', name: 'LG UltraWide 34"', category: 'MONITOR' },
    { assetTag: 'AST-DEMO-004', name: 'Logitech MX Keys', category: 'KEYBOARD' },
    { assetTag: 'AST-DEMO-005', name: 'Logitech MX Master 3', category: 'MOUSE' },
  ];
  for (const spec of assetSpecs) {
    await call('POST', '/assets', { body: spec });
  }

  // 7. Users — 3 IT staff, 1 IT manager, 10 employees (direct create, mustChangePassword handled
  // client-side same as any admin-provisioned account — not exercised here, see accept-invite
  // flow in the walkthrough for that path instead).
  log('Creating IT Manager, IT staff, and employees...');
  const itManager = await call('POST', '/users', {
    body: {
      email: 'priya.manager@demo.techdesk.io', password: DEMO_PASSWORD,
      firstName: 'Priya', lastName: 'Manager', roleId: ROLES.IT_MANAGER, departmentId: departments.Operations,
    },
  });

  const staffNames = [
    { name: ['Alex', 'Rivera'], skills: ['networking', 'hardware'] },
    { name: ['Sam', 'Chen'], skills: ['software', 'security'] },
    { name: ['Jordan', 'Patel'], skills: ['hardware', 'software'] },
  ];
  const staff = [];
  for (const s of staffNames) {
    const [firstName, lastName] = s.name;
    const u = await call('POST', '/users', {
      body: {
        email: `${firstName.toLowerCase()}.${lastName.toLowerCase()}@demo.techdesk.io`,
        password: DEMO_PASSWORD, firstName, lastName, roleId: ROLES.IT_STAFF, departmentId: departments.Operations,
      },
    });
    staff.push(u);
    for (const skill of s.skills) {
      await call('POST', `/tickets/staff/${u.id}/skills`, { body: { skill } });
    }
  }

  const employeeNames = [
    ['Morgan', 'Lee'], ['Taylor', 'Kim'], ['Casey', 'Nguyen'], ['Riley', 'Brooks'], ['Jamie', 'Ortiz'],
    ['Drew', 'Bailey'], ['Avery', 'Foster'], ['Quinn', 'Reyes'], ['Skyler', 'Simmons'], ['Reese', 'Coleman'],
  ];
  const deptCycle = ['Engineering', 'Sales', 'Finance', 'Operations'];
  const employees = [];
  for (let i = 0; i < employeeNames.length; i++) {
    const [firstName, lastName] = employeeNames[i];
    const u = await call('POST', '/users', {
      body: {
        email: `${firstName.toLowerCase()}.${lastName.toLowerCase()}@demo.techdesk.io`,
        password: DEMO_PASSWORD, firstName, lastName,
        roleId: ROLES.EMPLOYEE, departmentId: departments[deptCycle[i % deptCycle.length]],
      },
    });
    employees.push(u);
  }
  log(`Created ${employees.length} employees, ${staff.length} IT staff, 1 IT manager.`);

  // 8. Log each employee in once (their own JWT is needed to create tickets as themselves).
  async function loginAs(email) {
    const r = await req('POST', '/auth/login', { body: { email, password: DEMO_PASSWORD }, tenant: TENANT_IDENTIFIER });
    return r.accessToken;
  }
  const employeeTokens = [];
  for (const e of employees) employeeTokens.push(await loginAs(e.email));
  const staffTokens = [];
  for (const s of staff) staffTokens.push(await loginAs(s.email));
  const managerToken = await loginAs(itManager.email);

  // 9. 20 tickets across categories/employees, with descriptions that naturally hit different
  // priority buckets via the rule engine seeded above.
  log('Creating 20 tickets...');
  const ticketSpecs = [
    { title: 'VPN completely down for the whole team', description: 'Our office VPN has been unreachable since this morning, nobody can connect.', category: 'Network' },
    { title: 'Suspicious login attempt on my account', description: 'I think my account was compromised — I see a login from a country I have never visited.', category: 'Security' },
    { title: 'Laptop screen is dead', description: 'My laptop screen is completely dead, it just shows a black screen on boot.', category: 'Hardware' },
    { title: 'Excel keeps crashing on large files', description: 'Excel crashes every time I open a spreadsheet over 10MB, not working reliably.', category: 'Software' },
    { title: 'Office wifi keeps disconnecting', description: 'The wifi in the east wing drops every 10 minutes, very disruptive during calls.', category: 'Network' },
    { title: 'New hire needs software installed', description: 'Please install the standard software bundle for our new starter next week.', category: 'Software' },
    { title: 'Ransomware pop-up on shared drive', description: 'A ransomware note appeared on a shared drive folder, this looks like a breach.', category: 'Security' },
    { title: 'Monitor flickering constantly', description: 'My second monitor flickers constantly and is not working properly.', category: 'Hardware' },
    { title: 'Printer offline in finance', description: 'The finance floor printer has been offline since yesterday.', category: 'Hardware' },
    { title: 'Need access to shared Slack channel', description: 'Could I get access to the #ops-alerts channel please.', category: 'Software' },
    { title: 'Internet outage in the whole building', description: 'The building internet is down, this is affecting every team right now.', category: 'Network' },
    { title: 'Password reset for shared mailbox', description: 'We need the shared support mailbox password reset, current one is compromised.', category: 'Security' },
    { title: 'Keyboard keys not registering', description: 'Several keys on my keyboard are not working properly and it is broken.', category: 'Hardware' },
    { title: 'License expired for design tool', description: 'Our design software license expired and needs renewing.', category: 'Software' },
    { title: 'VPN unreachable from home office', description: 'I cannot connect to VPN at all when working from home, totally unreachable.', category: 'Network' },
    { title: 'Laptop fan making loud noise', description: 'My laptop fan is extremely loud, might be a hardware fault.', category: 'Hardware' },
    { title: 'App crashes on startup', description: 'The internal reporting app crashes immediately on startup, not working at all.', category: 'Software' },
    { title: 'Badge access not working at east door', description: 'My badge does not open the east door anymore, this looks like an access/security issue.', category: 'Security' },
    { title: 'Docking station not detecting monitors', description: 'My docking station stopped detecting both monitors, seems broken.', category: 'Hardware' },
    { title: 'Slow network speeds all afternoon', description: 'Network has been very slow all afternoon across the whole office, near outage levels.', category: 'Network' },
  ];

  const tickets = [];
  for (let i = 0; i < ticketSpecs.length; i++) {
    const spec = ticketSpecs[i];
    const token = employeeTokens[i % employeeTokens.length];
    const t = await req('POST', '/tickets', {
      token, tenant: TENANT_IDENTIFIER,
      body: { title: spec.title, description: spec.description, categoryId: categories[spec.category] },
    });
    tickets.push(t);
  }
  log(`Created ${tickets.length} tickets.`);

  // 10. Drive a realistic spread of statuses. TicketStatusMachine.java's real transition graph:
  //   OPEN -[COMPANY_ADMIN/IT_MANAGER]-> AUTO_ASSIGNED -[IT_STAFF]-> IN_PROGRESS
  //     -[IT_STAFF]-> {WAITING_FOR_EMPLOYEE, ESCALATED, RESOLVED}
  //   RESOLVED -[EMPLOYEE]-> CLOSED or REOPENED; REOPENED -[IT_STAFF]-> IN_PROGRESS
  //
  // NOTE: auto-assignment can already fire synchronously at ticket-creation time (if a scored
  // staff match exists), landing a brand-new ticket on AUTO_ASSIGNED with version 1 instead of
  // the assumed OPEN/version-0 starting point. So `advance()` always re-fetches the ticket's
  // actual current status/version first and skips any step already satisfied, rather than
  // assuming a fixed starting state — discovered by an actual 409 on the first attempt.
  async function advance(ticketId, path) {
    let current = await req('GET', `/tickets/${ticketId}`, { token: managerToken, tenant: TENANT_IDENTIFIER });
    for (const [status, token] of path) {
      if (current.status === status) continue;
      // Something else (SLA scan, notification listener, etc.) can bump a ticket's version
      // between our GET and PATCH — retry with freshly-fetched state rather than aborting
      // the whole seed run over a transient optimistic-lock conflict.
      for (let attempt = 0; ; attempt++) {
        try {
          current = await req('PATCH', `/tickets/${ticketId}/status`, {
            token, tenant: TENANT_IDENTIFIER, body: { newStatus: status, version: current.version },
          });
          break;
        } catch (err) {
          if (err.status === 409 && attempt < 3) {
            current = await req('GET', `/tickets/${ticketId}`, { token: managerToken, tenant: TENANT_IDENTIFIER });
            if (current.status === status) break; // someone/something already got us there
            continue;
          }
          throw err;
        }
      }
    }
    return current;
  }

  const staffTok = staffTokens[0];
  const empTok = employeeTokens[0];
  const AA = ['AUTO_ASSIGNED', managerToken];
  const IP = ['IN_PROGRESS', staffTok];

  // tickets[0]: leave as-is (OPEN, or AUTO_ASSIGNED if auto-assignment already claimed it)

  // tickets[1]: -> AUTO_ASSIGNED only
  await advance(tickets[1].id, [AA]);

  // tickets[2..6]: -> IN_PROGRESS
  for (const idx of [2, 3, 4, 5, 6]) {
    await advance(tickets[idx].id, [AA, IP]);
  }

  // tickets[7..9]: -> RESOLVED
  for (const idx of [7, 8, 9]) {
    await advance(tickets[idx].id, [AA, IP, ['RESOLVED', staffTok]]);
  }

  // tickets[10..11]: -> RESOLVED -> CLOSED
  for (const idx of [10, 11]) {
    await advance(tickets[idx].id, [AA, IP, ['RESOLVED', staffTok], ['CLOSED', empTok]]);
  }

  // tickets[12]: -> RESOLVED -> REOPENED -> IN_PROGRESS
  await advance(tickets[12].id, [AA, IP, ['RESOLVED', staffTok], ['REOPENED', empTok], ['IN_PROGRESS', staffTok]]);

  // tickets[13..14]: -> WAITING_FOR_EMPLOYEE
  for (const idx of [13, 14]) {
    await advance(tickets[idx].id, [AA, IP, ['WAITING_FOR_EMPLOYEE', staffTok]]);
  }

  // tickets[15..16]: -> ESCALATED
  for (const idx of [15, 16]) {
    await advance(tickets[idx].id, [AA, IP, ['ESCALATED', staffTok]]);
  }

  // tickets[17]: ESCALATED -> RESOLVED (via manager)
  await advance(tickets[17].id, [AA, IP, ['ESCALATED', staffTok], ['RESOLVED', managerToken]]);

  // tickets[18..19]: left AUTO_ASSIGNED only (another common real-world state)
  for (const idx of [18, 19]) {
    await advance(tickets[idx].id, [AA]);
  }

  log('Ticket status spread: 1 OPEN, 4 AUTO_ASSIGNED, 5 IN_PROGRESS, 2 WAITING_FOR_EMPLOYEE, 2 ESCALATED, 4 RESOLVED, 2 CLOSED, 1 REOPENED->IN_PROGRESS.');

  // 11. A few comments for realism.
  log('Adding comments...');
  await req('POST', `/tickets/${tickets[2].id}/comments`, {
    token: staffTok, tenant: TENANT_IDENTIFIER, body: { commentText: 'Looking into this now.', isInternal: false },
  });
  await req('POST', `/tickets/${tickets[2].id}/comments`, {
    token: staffTok, tenant: TENANT_IDENTIFIER, body: { commentText: 'Internal note: checked router logs, escalating to network team.', isInternal: true },
  });

  // 12. A handful of gadget requests in different states.
  log('Creating gadget requests...');
  await req('POST', '/gadget-requests', {
    token: employeeTokens[2], tenant: TENANT_IDENTIFIER,
    body: { gadgetType: 'MONITOR', reason: 'Need a second monitor for the new role.' },
  });
  const g2 = await req('POST', '/gadget-requests', {
    token: employeeTokens[3], tenant: TENANT_IDENTIFIER,
    body: { gadgetType: 'LAPTOP', reason: 'Current laptop is out of warranty and failing.' },
  });
  await req('PATCH', `/gadget-requests/${g2.id}/approve`, { token: managerToken, tenant: TENANT_IDENTIFIER });
  await req('POST', '/gadget-requests', {
    token: employeeTokens[4], tenant: TENANT_IDENTIFIER,
    body: { gadgetType: 'KEYBOARD', reason: 'Current one has several broken keys.' },
  });

  // Because every ticket was driven through its lifecycle via the API within this single run,
  // resolved_at ends up ~seconds after created_at — so the ticket-summary report's average
  // resolution time reads ~0. Backdate resolved tickets to realistic, varied durations (1..36h)
  // and clear any stale resolved_at left on reopened tickets, so reports look believable.
  // Best-effort DB patch via docker exec — if psql/docker isn't reachable, the seed still
  // succeeds (the API-driven data is all present; only the resolution timings stay near-zero).
  backdateResolutionTimes();

  // These demo accounts are provisioned via POST /users, which stamps must_change_password=true
  // (the temp-password path). That's correct for a real admin-created user, but the demo logins
  // all share DEMO_PASSWORD and are meant to sign straight in (the walkthrough relies on it), so
  // clear the flag here. Real forced-change is still exercised by the super-admin -> new tenant
  // admin path, whose flag is left set.
  clearForcedPasswordForSeededUsers();

  log('');
  log('=== Seed complete ===');
  log(`Tenant: ${COMPANY_NAME} (workspace ID: ${TENANT_IDENTIFIER})`);
  log(`Company Admin: admin@demo.techdesk.io / ${DEMO_PASSWORD}`);
  log(`IT Manager:    priya.manager@demo.techdesk.io / ${DEMO_PASSWORD}`);
  log(`IT Staff:      alex.rivera@demo.techdesk.io / ${DEMO_PASSWORD} (+ sam.chen, jordan.patel)`);
  log(`Employees:     morgan.lee@demo.techdesk.io / ${DEMO_PASSWORD} (+ 9 more, see script for full list)`);
}

// Best-effort DB patch (see call site). Runs via `docker exec postgres psql`, SQL piped on
// stdin to avoid shell-quote issues. DB user/name match .env (techadmin/techdesk). Never throws
// — a failure here just leaves resolution timings near-zero, everything else is intact.
function backdateResolutionTimes() {
  const schema = `tenant_${TENANT_IDENTIFIER}`;
  const sql = `
    UPDATE ${schema}.tickets
      SET resolved_at = created_at + make_interval(hours => (abs(hashtext(id::text)) % 36) + 1)
      WHERE status IN ('RESOLVED','CLOSED')
        AND resolved_at IS NOT NULL
        AND resolved_at - created_at < interval '5 minutes';
    UPDATE ${schema}.tickets
      SET resolved_at = NULL
      WHERE status NOT IN ('RESOLVED','CLOSED')
        AND resolved_at IS NOT NULL;
  `;
  try {
    execSync('docker exec -i postgres psql -U techadmin -d techdesk -v ON_ERROR_STOP=1', {
      input: sql, stdio: ['pipe', 'ignore', 'pipe'], timeout: 30000,
    });
    log('Backdated resolved-ticket timestamps to realistic durations (report averages now realistic).');
  } catch (e) {
    log(`(skipped resolution-time backdating — ${String(e.message).split('\n')[0]}; API data is still complete)`);
  }
}

// Best-effort DB patch (see call site). Clears must_change_password on every seeded account so the
// shared DEMO_PASSWORD logs straight in. Never throws — a failure just leaves the flag set, which
// at worst forces a one-time password change in the UI for those demo accounts.
function clearForcedPasswordForSeededUsers() {
  const schema = `tenant_${TENANT_IDENTIFIER}`;
  const sql = `UPDATE ${schema}.users SET must_change_password = false WHERE must_change_password = true;`;
  try {
    execSync('docker exec -i postgres psql -U techadmin -d techdesk -v ON_ERROR_STOP=1', {
      input: sql, stdio: ['pipe', 'ignore', 'pipe'], timeout: 30000,
    });
    log('Cleared forced-password-change on seeded demo accounts (they sign in with DemoPass123!).');
  } catch (e) {
    log(`(skipped clearing forced-password flag — ${String(e.message).split('\n')[0]}; demo accounts may prompt a one-time password change)`);
  }
}

main().catch((err) => {
  console.error('[seed] FAILED:', err.message);
  process.exit(1);
});
