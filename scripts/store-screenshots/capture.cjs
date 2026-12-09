const { chromium } = require('playwright');
const seed = require('./seed.cjs');
const URL = 'http://localhost:4173/';
(async () => {
  const b = await chromium.launch();
  for (const theme of ['light', 'dark']) {
    const suffix = theme === 'dark' ? '-dark' : '';
    const ctx = await b.newContext({ viewport: { width: 360, height: 640 }, deviceScaleFactor: 3, colorScheme: theme, isMobile: true, hasTouch: true, reducedMotion: 'reduce' });
    const p = await ctx.newPage();
    await p.clock.install({ time: new Date('2026-12-09T17:30:00') });
    const data = JSON.stringify(seed(theme));
    await p.addInitScript((d) => { if (!sessionStorage.getItem('seeded')) { localStorage.setItem('fittrack:v1', d); sessionStorage.setItem('seeded', '1'); } }, data);
    const shot = async (name) => { await p.waitForTimeout(500); await p.screenshot({ path: `docs/play-store/png/${name}${suffix}.png` }); };
    const go = async (hash) => { await p.goto(URL + '#' + hash); await p.waitForTimeout(600); };

    await go('/'); await shot('1-progress');

    await go('/'); await p.getByRole('link', { name: /Bench press/ }).first().click(); await p.waitForTimeout(600);
    const lineCard = p.locator('.card', { has: p.getByRole('heading', { name: /week over week/ }) }).first();
    await lineCard.locator('summary').click();
    await lineCard.evaluate((el) => window.scrollTo(0, el.getBoundingClientRect().top + scrollY - 12));
    await shot('3-week-over-week');

    await go('/');
    const vol = p.locator('.card', { has: p.getByRole('heading', { name: 'Weekly volume' }) }).first();
    await vol.evaluate((el) => window.scrollTo(0, el.getBoundingClientRect().top + scrollY - 12));
    await shot('4-volume');

    await go('/plan');
    await p.getByRole('button', { name: /Upper B/ }).first().click();
    await p.evaluate(() => window.scrollTo(0, 0));
    await shot('5-plan');

    await go('/log');
    await p.getByRole('button', { name: /Upper B/ }).first().click(); await p.waitForTimeout(300);
    const card = p.locator('.log-card').first();
    await card.locator('input').nth(0).fill('30');
    await card.locator('input').nth(1).fill('11');
    await p.locator('body').click({ position: { x: 5, y: 5 } }).catch(() => {});
    await p.evaluate(() => document.activeElement?.blur());
    await p.clock.runFor(2000);
    const head = p.locator('.day-fold.is-open').first();
    await head.evaluate((el) => window.scrollTo(0, el.getBoundingClientRect().top + scrollY - 16));
    await shot('2-log');
    await ctx.close();
  }
  await b.close();
})();
