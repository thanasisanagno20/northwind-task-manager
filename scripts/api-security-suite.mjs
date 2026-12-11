// API security suite (test layer L4): checks the RUNNING stack from the outside, like an attacker or a normal client.
// Start the stack first (`docker compose up --build --wait`), then run: node scripts/api-security-suite.mjs
// It uses only Node's built-in test runner and fetch, so there is nothing to install.

// The built-in test runner: `test` defines one test, `describe` groups tests, `before`/`after` run once around a group.
import { test, describe, before, after } from 'node:test';
// `assert` gives us the checks (equal, ok, ...); `strict` makes == behave like === (no surprising conversions).
import assert from 'node:assert/strict';
// `crypto` creates the random PKCE secret and its hash.
import crypto from 'node:crypto';
// `execFileSync` runs a command (here: docker compose) and returns what it printed.
import { execFileSync } from 'node:child_process';

// ---------- settings (every value can be overridden with an environment variable) ----------
// The public address of the application (nginx). The browser uses this one; so do we.
const APP = process.env.APP_URL ?? 'http://localhost:4200';
// The public address of Keycloak. Tokens are issued by this address, so we must use it too.
const KC = process.env.KEYCLOAK_URL ?? 'http://localhost:8080';
// The backend published directly (only for Swagger); we use it to check that nothing dangerous is exposed there.
const BACKEND = process.env.BACKEND_URL ?? 'http://localhost:8081';
// The realm (user database) of the application.
const REALM = `${KC}/realms/northwind`;
// The client the Angular app uses to sign in.
const CLIENT_ID = 'task-manager-frontend';
// The only redirect address registered for that client.
const REDIRECT = 'http://localhost:4200/';
// Fixed ids of the demo users (they are written in the realm file), needed to assign tasks.
const IDS = {
  alice: 'a11ce000-0000-4000-8000-000000000001', // the assigner
  bob: 'b0b00000-0000-4000-8000-000000000002', //   an assignee
  carol: 'ca201000-0000-4000-8000-000000000003', // another assignee
};

// ---------- helpers ----------
// Reads a demo password: first from an environment variable (CI), otherwise from the secrets file inside the container.
function passwordOf(user) {
  // e.g. NORTHWIND_ALICE_PASSWORD
  const fromEnv = process.env[`NORTHWIND_${user.toUpperCase()}_PASSWORD`];
  // An explicitly given password wins.
  if (fromEnv) return fromEnv;
  // Otherwise ask the keycloak container for the generated secret file and remove the trailing newline.
  return execFileSync('docker', ['compose', 'exec', '-T', 'keycloak', 'cat', `/secrets/demo_${user}_password`], {
    encoding: 'utf8', // return text, not bytes
    env: { ...process.env, MSYS_NO_PATHCONV: '1' }, // stop Git Bash on Windows from rewriting the /secrets path
  }).trim();
}

// Encodes bytes the way PKCE needs it: base64 with URL-safe characters and no "=" padding.
const base64Url = (bytes) => bytes.toString('base64').replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');

// Signs in through the REAL login page with Authorization Code + PKCE (never the password grant) and returns the access token.
async function login(user) {
  // PKCE: a random secret ("verifier") that only we know...
  const verifier = base64Url(crypto.randomBytes(32));
  // ...and its SHA-256 hash ("challenge"), which is sent first.
  const challenge = base64Url(crypto.createHash('sha256').update(verifier).digest());
  // Step 1: open the authorization page; Keycloak answers with the HTML login form and a session cookie.
  const authUrl = `${REALM}/protocol/openid-connect/auth?` + new URLSearchParams({
    client_id: CLIENT_ID, redirect_uri: REDIRECT, response_type: 'code', scope: 'openid',
    code_challenge: challenge, code_challenge_method: 'S256', state: base64Url(crypto.randomBytes(8)),
  });
  const page = await fetch(authUrl, { redirect: 'manual' });
  // Keep the cookies Keycloak set; the form submission must send them back.
  const cookies = page.headers.getSetCookie().map((c) => c.split(';')[0]).join('; ');
  // Find where the login form posts to.
  const action = (await page.text()).match(/id="kc-form-login"[^>]*action="([^"]+)"/)?.[1]?.replaceAll('&amp;', '&');
  assert.ok(action, `login form of ${user} not found`);
  // Step 2: submit user name and password like a browser would.
  const submit = await fetch(action, {
    method: 'POST', redirect: 'manual',
    headers: { 'content-type': 'application/x-www-form-urlencoded', cookie: cookies },
    body: new URLSearchParams({ username: user, password: passwordOf(user) }),
  });
  // Keycloak answers with a redirect whose address carries the one-time "code".
  const code = new URL(submit.headers.get('location')).searchParams.get('code');
  // Step 3: exchange the code (plus our verifier) for the tokens.
  const token = await fetch(`${REALM}/protocol/openid-connect/token`, {
    method: 'POST', headers: { 'content-type': 'application/x-www-form-urlencoded' },
    body: new URLSearchParams({ grant_type: 'authorization_code', client_id: CLIENT_ID, code, redirect_uri: REDIRECT, code_verifier: verifier }),
  });
  // Return only the access token (the bearer token for the API).
  return (await token.json()).access_token;
}

// Calls the API through nginx, optionally with a token and a JSON body; returns the status, the JSON body and the headers.
async function api(token, method, path, body) {
  const response = await fetch(`${APP}/api${path}`, {
    method,
    headers: { ...(token ? { authorization: `Bearer ${token}` } : {}), ...(body ? { 'content-type': 'application/json' } : {}) },
    body: body ? JSON.stringify(body) : undefined,
  });
  // The body can be empty (204) or not JSON (for example nginx's own 429 page), so read it as text first.
  const text = await response.text();
  let parsed = null; // stays null when there is nothing to parse
  try { parsed = text ? JSON.parse(text) : null; } catch { /* not JSON: keep null */ }
  return { status: response.status, body: parsed, headers: response.headers };
}

// A valid body for creating a task; tests override single fields to make it invalid.
const taskBody = (overrides = {}) => ({
  title: 'L4 task', description: 'created by scripts/api-security-suite.mjs',
  priority: 'LOW', dueDate: '2030-01-01', assigneeId: IDS.carol, ...overrides,
});

// ---------- the tests ----------
describe('API security suite', () => {
  // One token per user, created once before all tests (logging in is slow compared to the checks).
  let alice, bob, carol;

  // Deletes every task that this suite created (they all have a title starting with "L4 ").
  async function removeSuiteTasks() {
    const all = (await api(alice, 'GET', '/tasks')).body ?? [];
    for (const task of all.filter((t) => t.title.startsWith('L4 '))) await api(alice, 'DELETE', `/tasks/${task.id}`);
  }

  before(async () => {
    [alice, bob, carol] = await Promise.all([login('alice'), login('bob'), login('carol')]);
    // Remove leftovers of an earlier run that was interrupted.
    await removeSuiteTasks();
  });

  after(async () => {
    // The rate-limit test floods the API; wait until nginx lets requests through again, then clean up.
    await new Promise((resolve) => setTimeout(resolve, 4000));
    await removeSuiteTasks();
  });

  describe('401: no or bad token', () => {
    // Every protected endpoint must refuse a request without a token.
    for (const [method, path] of [['GET', '/me'], ['GET', '/tasks'], ['POST', '/tasks'], ['GET', '/users/assignees'], ['GET', '/tasks/1'], ['DELETE', '/tasks/1']]) {
      test(`${method} /api${path} without token`, async () => {
        const r = await api(undefined, method, path, method === 'POST' ? taskBody() : undefined);
        assert.equal(r.status, 401);
        // Errors use the standard problem format (RFC 9457), never an HTML page or a stack trace.
        assert.match(r.headers.get('content-type'), /application\/problem\+json/);
      });
    }

    test('a made-up token is rejected', async () => {
      assert.equal((await api('not.a.jwt', 'GET', '/tasks')).status, 401);
    });

    test('a token with a broken signature is rejected', async () => {
      // Change the last characters of a real token: the signature no longer matches.
      const tampered = alice.slice(0, -4) + (alice.endsWith('AAAA') ? 'BBBB' : 'AAAA');
      assert.equal((await api(tampered, 'GET', '/tasks')).status, 401);
    });

    test('a token with the algorithm "none" is rejected', async () => {
      // Classic attack: an unsigned token claiming alg=none.
      const header = Buffer.from('{"alg":"none","typ":"JWT"}').toString('base64url');
      const payload = Buffer.from(JSON.stringify({ iss: REALM, aud: 'task-manager-backend', sub: IDS.alice, realm_access: { roles: ['assigner'] }, exp: 4102444800 })).toString('base64url');
      assert.equal((await api(`${header}.${payload}.`, 'GET', '/tasks')).status, 401);
    });
  });

  describe('403: the role decides which endpoints', () => {
    test('an assignee cannot create tasks', async () => {
      assert.equal((await api(bob, 'POST', '/tasks', taskBody({ assigneeId: IDS.bob }))).status, 403);
    });
    test('an assignee cannot delete tasks', async () => {
      assert.equal((await api(bob, 'DELETE', '/tasks/1')).status, 403);
    });
    test('an assignee cannot list assignable users', async () => {
      assert.equal((await api(bob, 'GET', '/users/assignees')).status, 403);
    });
  });

  describe('404: the ownership decides which objects (no id enumeration)', () => {
    // A task that belongs to carol, created by alice for these tests.
    let carolsTask;
    before(async () => {
      const r = await api(alice, 'POST', '/tasks', taskBody());
      assert.equal(r.status, 201);
      carolsTask = r.body;
    });

    test('the assignee sees only their own tasks in the list', async () => {
      const list = (await api(bob, 'GET', '/tasks')).body;
      assert.ok(list.length > 0);
      assert.ok(list.every((t) => t.assignee.username === 'bob'));
    });
    test('bob cannot read carol\'s task', async () => {
      assert.equal((await api(bob, 'GET', `/tasks/${carolsTask.id}`)).status, 404);
    });
    test('bob cannot change carol\'s task status', async () => {
      assert.equal((await api(bob, 'PATCH', `/tasks/${carolsTask.id}/status`, { status: 'IN_PROGRESS', version: carolsTask.version })).status, 404);
    });
    test('bob cannot read carol\'s history or comments', async () => {
      assert.equal((await api(bob, 'GET', `/tasks/${carolsTask.id}/history`)).status, 404);
      assert.equal((await api(bob, 'GET', `/tasks/${carolsTask.id}/comments`)).status, 404);
    });
    test('a task that does not exist looks the same as a foreign one', async () => {
      assert.equal((await api(bob, 'GET', '/tasks/999999999')).status, 404);
    });
  });

  describe('400 and 409: input and state rules', () => {
    let task;
    before(async () => {
      const r = await api(alice, 'POST', '/tasks', taskBody({ title: 'L4 state rules' }));
      task = r.body;
    });

    test('a blank title is rejected with field errors', async () => {
      const r = await api(alice, 'POST', '/tasks', taskBody({ title: '   ' }));
      assert.equal(r.status, 400);
      assert.ok(Array.isArray(r.body.errors) && r.body.errors.length > 0);
    });
    test('an overlong title is rejected', async () => {
      assert.equal((await api(alice, 'POST', '/tasks', taskBody({ title: 'x'.repeat(201) }))).status, 400);
    });
    test('an assigner cannot assign a task to themselves', async () => {
      assert.equal((await api(alice, 'POST', '/tasks', taskBody({ assigneeId: IDS.alice }))).status, 400);
    });
    test('the status change needs a version', async () => {
      assert.equal((await api(carol, 'PATCH', `/tasks/${task.id}/status`, { status: 'IN_PROGRESS' })).status, 400);
    });
    test('a legal move works, then a stale version gets 409 concurrent-modification', async () => {
      const ok = await api(carol, 'PATCH', `/tasks/${task.id}/status`, { status: 'IN_PROGRESS', version: task.version });
      assert.equal(ok.status, 200);
      const stale = await api(carol, 'PATCH', `/tasks/${task.id}/status`, { status: 'BLOCKED', version: task.version });
      assert.equal(stale.status, 409);
      assert.match(stale.body.type, /concurrent-modification/);
    });
    test('an assignee cannot move a task backwards (409 invalid-status-transition)', async () => {
      const current = (await api(carol, 'GET', `/tasks/${task.id}`)).body;
      const r = await api(carol, 'PATCH', `/tasks/${task.id}/status`, { status: 'TODO', version: current.version });
      assert.equal(r.status, 409);
      assert.match(r.body.type, /invalid-status-transition/);
    });
    test('an edit with a stale version gets 409', async () => {
      const r = await api(alice, 'PUT', `/tasks/${task.id}`, taskBody({ version: 0 }));
      assert.equal(r.status, 409);
    });
  });

  describe('identity provider rules (Keycloak)', () => {
    test('the password grant is switched off', async () => {
      const r = await fetch(`${REALM}/protocol/openid-connect/token`, {
        method: 'POST', headers: { 'content-type': 'application/x-www-form-urlencoded' },
        body: new URLSearchParams({ grant_type: 'password', client_id: CLIENT_ID, username: 'alice', password: passwordOf('alice') }),
      });
      // Keycloak answers 400 (unauthorized_client); the important part: no token is issued.
      assert.ok(r.status >= 400 && r.status < 500);
      assert.equal((await r.json()).access_token, undefined);
    });
    test('PKCE is mandatory (a login request without a challenge is refused)', async () => {
      const r = await fetch(`${REALM}/protocol/openid-connect/auth?` + new URLSearchParams({ client_id: CLIENT_ID, redirect_uri: REDIRECT, response_type: 'code', scope: 'openid' }), { redirect: 'manual' });
      // Either an error page or a redirect that carries an "error" parameter; never the login form.
      const location = r.headers.get('location') ?? '';
      const body = r.status === 200 ? await r.text() : '';
      assert.ok(location.includes('error=') || !body.includes('kc-form-login'));
    });
    test('a foreign redirect address is refused', async () => {
      const r = await fetch(`${REALM}/protocol/openid-connect/auth?` + new URLSearchParams({ client_id: CLIENT_ID, redirect_uri: 'https://evil.example/', response_type: 'code', scope: 'openid', code_challenge: 'x'.repeat(43), code_challenge_method: 'S256' }), { redirect: 'manual' });
      assert.notEqual(r.status, 302); // no redirect to the foreign address
      assert.ok(!(r.headers.get('location') ?? '').includes('evil.example'));
    });
  });

  describe('web server and exposed surface', () => {
    test('nginx sends the security headers', async () => {
      const r = await fetch(`${APP}/`);
      assert.match(r.headers.get('content-security-policy'), /default-src 'self'/);
      assert.equal(r.headers.get('x-content-type-options'), 'nosniff');
      assert.equal(r.headers.get('x-frame-options'), 'DENY');
      assert.equal(r.headers.get('referrer-policy'), 'no-referrer');
    });
    test('the nonce changes with every response', async () => {
      const nonce = async () => (await (await fetch(`${APP}/`)).text()).match(/nonce="([^"]+)"/)?.[1];
      const [a, b] = [await nonce(), await nonce()];
      assert.ok(a && b && a !== b);
    });
    test('an API path that ends in .js still reaches the backend (not a static file)', async () => {
      const r = await api(undefined, 'GET', '/tasks.js');
      // 401 comes from the backend; a static-file lookup would have given 404.
      assert.equal(r.status, 401);
    });
    test('the backend exposes only the health endpoint of the actuator', async () => {
      for (const path of ['/actuator/env', '/actuator/heapdump', '/actuator/beans']) {
        const r = await fetch(`${BACKEND}${path}`);
        assert.ok([401, 403, 404].includes(r.status), `${path} answered ${r.status}`);
      }
    });
    test('the backend sends its own security headers too', async () => {
      const r = await fetch(`${BACKEND}/actuator/health`);
      assert.equal(r.headers.get('x-content-type-options'), 'nosniff');
      assert.equal(r.headers.get('x-frame-options'), 'DENY');
    });
  });

  // Runs last: it deliberately floods the API, which makes nginx answer 429 for a moment.
  describe('rate limit', () => {
    test('a flood of requests from one client gets 429', async () => {
      const results = await Promise.all(Array.from({ length: 150 }, () => fetch(`${APP}/api/tasks`).then((r) => r.status)));
      assert.ok(results.includes(429), 'expected at least one 429');
    });
  });
});
