const { chromium } = require('playwright');
const fs = require('fs');
const path = require('path');

(async () => {
  const outDir = 'g:/Vehiwallet/web_app/test_reports/2026-02-15/screenshots';
  fs.mkdirSync(outDir, { recursive: true });

  const email = 'vehiwallet.qa.analytics.20260215105007@example.com';
  const password = process.env.QA_PASSWORD;

  const browser = await chromium.launch({ headless: true });
  const context = await browser.newContext({ viewport: { width: 1600, height: 1000 }, acceptDownloads: true });
  const page = await context.newPage();

  await page.goto('http://127.0.0.1:4173/user_auth.html', { waitUntil: 'domcontentloaded' });
  await page.fill('#login-email', email);
  await page.fill('#login-password', password);
  await page.click('#login-form button[type="submit"]');

  await page.waitForURL(/web_page\.html|analytics\.html/, { timeout: 60000 });
  await page.goto('http://127.0.0.1:4173/analytics.html', { waitUntil: 'networkidle' });
  await page.waitForTimeout(3000);
  await page.screenshot({ path: path.join(outDir, 'analytics_default.png'), fullPage: true });

  // Apply date preset + category filter
  await page.click('#preset-90d');
  await page.waitForTimeout(1500);
  await page.uncheck('#cat-service');
  await page.uncheck('#cat-other');
  await page.waitForTimeout(1200);
  await page.screenshot({ path: path.join(outDir, 'analytics_90d_fuel_only.png'), fullPage: true });

  // Custom range and all categories
  await page.check('#cat-service');
  await page.check('#cat-other');
  await page.fill('#from-date', '2025-01-01');
  await page.fill('#to-date', '2025-12-31');
  await page.dispatchEvent('#to-date', 'change');
  await page.waitForTimeout(1200);
  await page.screenshot({ path: path.join(outDir, 'analytics_custom_range_2025.png'), fullPage: true });

  // Export CSV and save
  const [ download ] = await Promise.all([
    page.waitForEvent('download', { timeout: 20000 }),
    page.click('#export-csv')
  ]);
  const saveAs = path.join(outDir, 'analytics_export_from_ui.csv');
  await download.saveAs(saveAs);

  await browser.close();
  console.log(JSON.stringify({ ok: true, outDir, files: fs.readdirSync(outDir) }, null, 2));
})();
