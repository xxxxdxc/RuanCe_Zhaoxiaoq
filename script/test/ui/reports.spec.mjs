// @ts-check
/**
 * Browser tests for the human interface.
 *
 * The whole backend is mocked with `page.route`, so this runs with no ThingsBoard and no
 * core: the page is loaded from the dev server, every `/api/**` call is answered from the
 * fixtures below, and the test asserts what an operator sees and can click.
 *
 * Requirements (not part of the workspace dependencies):
 *
 *   pnpm add -D @playwright/test
 *   pnpm exec playwright install chromium
 *
 * Then, with the console running (`pnpm dev:sconnect`, port 3001):
 *
 *   PLAYWRIGHT_BASE_URL=http://localhost:3001 pnpm exec playwright test script/test/ui
 *
 * `script/test/run.sh ui` does the same and skips politely when Playwright is missing.
 */
import { expect, test } from '@playwright/test';

const TENANT = '11111111-1111-1111-1111-111111111111';
const USER = '22222222-2222-2222-2222-222222222222';
const TEMPLATE = '33333333-3333-3333-3333-333333333333';

/** The fixtures the report page asks for, keyed by path suffix. */
const fixtures = {
  '/api/auth/user': {
    id: { entityType: 'USER', id: USER },
    tenantId: { entityType: 'TENANT', id: TENANT },
    authority: 'TENANT_ADMIN',
    email: 'tenant@example.org',
    name: 'tenant@example.org',
  },
  '/api/reportTemplateInfos/all': {
    data: [
      {
        id: { entityType: 'REPORT_TEMPLATE', id: TEMPLATE },
        name: 'Devices (CSV)',
        format: 'CSV',
        createdTime: 1_800_000_000_000,
      },
    ],
    totalElements: 1,
    totalPages: 1,
  },
  '/api/v2/reportInfos/all': {
    data: [
      {
        id: { entityType: 'REPORT', id: '44444444-4444-4444-4444-444444444444' },
        name: 'devices-2026-11-10.csv',
        format: 'CSV',
        public: false,
        createdTime: 1_800_000_000_000,
      },
    ],
    totalElements: 1,
    totalPages: 1,
  },
  '/api/scheduledReports': {
    data: [
      {
        id: { entityType: 'SCHEDULER_EVENT', id: '55555555-5555-5555-5555-555555555555' },
        name: 'Devices (CSV) schedule',
        enabled: true,
        templateInfo: { name: 'Devices (CSV)' },
        schedule: {
          startTime: 1_800_000_000_000,
          timezone: 'Europe/Kyiv',
          repeat: {
            endsOn: 1_800_600_000_000,
            repeatInterval: 1,
            timeUnit: 'DAYS',
            type: 'TIMER',
          },
        },
      },
    ],
    totalElements: 1,
    totalPages: 1,
  },
};

async function mockApi(page) {
  await page.route('**/api/**', async (route) => {
    const url = new URL(route.request().url());
    const match = Object.keys(fixtures).find((path) => url.pathname.endsWith(path));
    if (match) {
      await route.fulfill({ json: fixtures[match], status: 200 });
      return;
    }
    // Everything else the shell asks for (notifications, menus, settings) answers empty so
    // the page can finish loading; a test that needs one of them adds it above.
    await route.fulfill({ json: {}, status: 200 });
  });
}

test.beforeEach(async ({ page }) => {
  await mockApi(page);
  // The console stores its session in localStorage; without it the router sends the
  // browser to the login page.
  await page.addInitScript(({ user }) => {
    window.localStorage.setItem('vben-web-console-access-token', 'test-token');
    window.localStorage.setItem('vben-web-console-user-info', JSON.stringify(user));
  }, { user: fixtures['/api/auth/user'] });
});

test('the reports page lists stored documents', async ({ page }) => {
  await page.goto('/reports');

  await expect(page.getByText('devices-2026-11-10.csv')).toBeVisible();
  await expect(page.getByRole('button', { name: 'Generate report' })).toBeVisible();
  await expect(page.getByRole('button', { name: 'Store in list' })).toBeVisible();
});

test('the scheduled reports section shows the schedule and can pause it', async ({ page }) => {
  await page.goto('/reports');

  await expect(page.getByText('Scheduled reports')).toBeVisible();
  await expect(page.getByText('Devices (CSV) schedule')).toBeVisible();
  // The description is rendered from the schedule JSON, not from a stored string.
  await expect(page.getByText(/every day until/)).toBeVisible();

  const toggle = page.locator('button[role="switch"]').first();
  await expect(toggle).toHaveAttribute('aria-checked', 'true');
  await toggle.click();
  await expect(toggle).toHaveAttribute('aria-checked', 'false');
});

test('scheduling a report asks for the interval before it calls the API', async ({ page }) => {
  const requests = [];
  page.on('request', (request) => {
    if (request.method() === 'POST' && request.url().endsWith('/api/schedulerEvent')) {
      requests.push(request.postData());
    }
  });
  await page.goto('/reports');

  // Pick the template, then open the dialog.
  await page.getByRole('combobox').first().click();
  await page.keyboard.type('Devices');
  await page.keyboard.press('Enter');
  await page.getByRole('button', { name: 'Schedule…' }).click();

  await expect(page.getByRole('dialog')).toBeVisible();
  await expect(page.getByRole('dialog').getByText('Schedule report')).toBeVisible();
  await page.getByRole('button', { name: 'OK' }).click();

  await expect.poll(() => requests.length).toBe(1);
  const body = JSON.parse(requests[0]);
  expect(body.type).toBe('generateReport');
  expect(body.schedule.repeat.timeUnit).toBe('DAYS');
  // The renderer runs as a user, so the configuration has to name one.
  expect(body.configuration.userId.id).toBe(USER);
  expect(body.configuration.reportTemplateId.id).toBe(TEMPLATE);
});
