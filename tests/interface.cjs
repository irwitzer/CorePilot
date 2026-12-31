// Optional desktop smoke tests. Requires Playwright and local Chrome.
// Run with node tests/interface.cjs [path to standalone HTML].
const { chromium } = require('playwright');
const { pathToFileURL } = require('url'),
    path = require('path'),
    assert = require('node:assert/strict');
(async () => {
    const browser = await chromium.launch({ channel: 'chrome', headless: true });
    try {
        const page = await browser.newPage({ viewport: { width: 1280, height: 920 }, hasTouch: true });
        const errors = [];
        page.on('pageerror', (err) => {
            errors.push(err.message);
            console.log(err.message);
        });
        const open = async (file = process.argv[2] || path.join(__dirname, '../interface/index.html')) => {
            await page.goto(pathToFileURL(path.resolve(file)).href);
            await wait(300);
        };
        const wait = (n) => page.waitForTimeout(n),
            resize = async (width, height) => {
                await page.setViewportSize({ width, height });
                await wait(230);
            };
        const loc = (a) => page.locator('[data-a="' + a + '"]:visible:not([inert] *)').first(),
            click = async (a) => {
                await loc(a).click({ timeout: 2400 });
            };
        page.setDefaultTimeout(2800);
        await open();
        for (const i of [1, 2, 0]) {
            await click('tab:3');
            await click('start:' + i);
            assert.equal(await page.evaluate(() => tab), 3);
            await open();
            assert.equal(await page.evaluate(() => tab), i);
        }
        const state = () => page.evaluate(() => [d.pin, d.other, flight?.target ?? -1]);
        const seq = async (...args) => {
            for (const a of args) {
                await click(a);
                if (a === 'close') await wait(180);
            }
        };
        const move = async (src, dst) => {
            const a = await page.locator(src).boundingBox(),
                b = await page.locator(dst).boundingBox();
            await page.mouse.move(a.x + a.width / 2, a.y + a.height / 2);
            await page.mouse.down();
            await page.mouse.move(b.x + b.width / 2, b.y + b.height / 2, { steps: 10 });
            await page.mouse.up();
        };
        await move('.peer.live', '[data-peer="2"]');
        assert.deepEqual(await state(), [0, 1, 2]);
        await wait(1080);
        assert.deepEqual(await state(), [0, 2, -1]);
        console.log('drag ok');
        await click('undo');
        await wait(1150);
        assert.deepEqual(await state(), [0, 1, -1]);
        await seq('delay:0', 'fail', 'peer:2');
        await wait(450);
        assert.deepEqual(await state(), [0, 1, -1]);
        await click('undo');
        await wait(480);
        assert.deepEqual(await state(), [0, 2, -1]);
        console.log('fail retry ok');
        await seq('connections', 'pin:2');
        assert.deepEqual(await state(), [2, 0, -1]);
        await seq('connections', 'multi', 'confirm');
        assert.deepEqual(await state(), [2, -1, -1]);
        await seq('multi', 'peer:3');
        await wait(480);
        assert.deepEqual(await state(), [2, 3, -1]);
        console.log('pin ok');
        await seq('ambient', 'anc:1', 'wind', 'close', 'tab:1', 'eq:4', 'saveeq');
        await page.fill('#name', 'Klassik 2');
        await click('submit');
        assert.equal(await page.evaluate(() => d.custom[0].name), 'Klassik 2');
        await seq('transfer', 'export', 'import');
        assert.equal(await page.evaluate(() => d.custom.length), 2);
        console.log('eq ok');
        await seq('tab:2', 'rename:0');
        await page.fill('#name', 'X20 Arbeit');
        await page.keyboard.press('Enter');
        assert.equal(await page.evaluate(() => d.name), 'X20 Arbeit');
        await seq('add', 'model:2', 'found:2', 'submit');
        assert.equal(await page.evaluate(() => d.model), 'Life Q30');
        await seq('switch', 'select:2', 'tab:3', 'notification', 'slot:0', 'choice:0', 'close');
        assert.equal(await page.evaluate(() => d.slots[0]), -1);
        console.log('devices ok');
        await seq('tab:2', 'select:0', 'tab:3', 'keys', 'ear:1', 'key:0', 'choice:1', 'close');
        assert.equal(await page.evaluate(() => d.keys[1][0]), 'Leiser');
        await seq('profiles', 'addprofile');
        await page.fill('#name', 'Zug');
        await seq('submit', 'include:3:0', 'profiles', 'apply:3');
        assert.equal(await page.evaluate(() => d.active), 3);
        await seq('dark', 'tab:0');
        await wait(450);
        await seq('reset', 'confirm');
        assert.equal(await page.evaluate(() => d.name), 'Sport X20');
        console.log('profiles ok');
        await resize(360, 740);
        await loc('peer:3').tap();
        await wait(1150);
        assert.deepEqual(await state(), [0, 3, -1]);
        console.log('touch ok');
        for (const a of ['tab:0', 'tab:1', 'tab:2', 'tab:3']) {
            await click(a);
            await wait(220);
            assert.equal(await page.evaluate(() => view.scrollWidth - view.clientWidth), 0);
        }
        assert.deepEqual(errors, []);
        console.log('PASS');
        await resize(1280, 920);
        await extra();
        async function extra() {
            await open();
            const seq = async (...args) => {
                for (const a of args) {
                    await click(a);
                    if (a === 'close') await wait(220);
                }
            };
            await seq('connections', 'alias:2', 'sourceicon:4');
            await page.fill('#name', 'Büro-TV');
            await seq('submit', 'close');
            assert.equal(await page.evaluate(() => d.icons[2]), 'tv');
            await seq('connections', 'forget:2', 'confirm', 'restore:2', 'submit', 'close');
            await seq('tab:3', 'intro', 'deny', 'intro', 'allow', 'add');
            await page.fill('#search', 'motion');
            await seq('model:1', 'found:1', 'submit');
            assert.ok(await page.evaluate(() => d.box));
            await seq('tab:2', 'disconnect', 'confirm', 'reconnect', 'settings', 'remove', 'confirm');
            await seq('ambient', 'anc:1', 'strength:2', 'mode:2', 'transparent:1', 'close');
            await seq(
                'tab:3',
                'sim',
                'delay:2',
                'fail',
                'close',
                'alt',
                'reduce',
                'log',
                'clearlog',
                'close'
            );
            await seq('transfer', 'import');
            assert.ok(await page.locator('#error').textContent());
            await seq('legacy');
            assert.equal(await page.evaluate(() => d.legacy), false);
            assert.deepEqual(errors, []);
            console.log('PASS extra');
        }
        await open();
        await resize(390, 844);
        const cdp = await page.context().newCDPSession(page);
        const touch = (type, x, y) =>
            cdp.send('Input.dispatchTouchEvent', {
                type,
                touchPoints: type === 'touchEnd' ? [] : [{ x, y }],
            });
        const swipe = async (start, end) => {
            const a = await page.locator(start).boundingBox(),
                b = await page.locator(end).boundingBox();
            const x = a.x + a.width / 2,
                y = a.y + a.height / 2;
            await touch('touchStart', x, y);
            for (let i = 1; i <= 12; i++)
                await touch(
                    'touchMove',
                    x + ((b.x + b.width / 2 - x) * i) / 12,
                    y + ((b.y + b.height / 2 - y) * i) / 12
                );
            await touch('touchEnd');
        };
        await swipe('.peer.live', '[data-peer="3"]');
        await wait(1200);
        assert.deepEqual(await page.evaluate(() => [d.other, d.pin]), [3, 0]);
        await swipe('.art img', '[data-peer="2"]');
        await wait(1200);
        assert.deepEqual(await page.evaluate(() => [d.other, d.pin]), [2, 0]);
        console.log('Touch drag from active peer & product OK');
        await click('connections');
        await wait(350);
        await swipe('.handle', '[data-a="alias:3"]');
        await wait(320);
        assert.ok(!(await page.locator('dialog').isVisible()));
        console.log('Sheet swipe OK');
        await click('tab:1');
        await wait(300);
        const b = await page.locator('.bands input').first().boundingBox();
        await page.mouse.click(b.x + b.width / 2, b.y + 14);
        assert.ok(await page.evaluate(() => d.bands[0] > 1));
        await page.mouse.move(320, 125);
        await page.mouse.down();
        await page.mouse.move(320, 44, { steps: 10 });
        await page.mouse.up();
        assert.ok(await page.evaluate(() => view.scrollTop > 0));
        console.log('slider & mouse scroll OK');
        await page.reload();
        await wait(350);
        for (const [w, h] of [
            [320, 600],
            [360, 780],
            [412, 915],
            [768, 1024],
            [1024, 680],
            [1440, 900],
        ]) {
            await resize(w, h);
            for (let k = 0; k < 4; k++) {
                await click('tab:' + k);
                await wait(210);
                assert.ok(
                    await page.evaluate(
                        () =>
                            view.scrollWidth === view.clientWidth &&
                            document.documentElement.scrollWidth <= innerWidth
                    ),
                    'overflow ' + w + ' ' + k
                );
            }
        }
        console.log('24 viewport checks OK');
        await open();
        await wait(500);
        await click('delay:0');
        const count = async () => {
            await cdp.send('HeapProfiler.collectGarbage');
            return cdp.send('Memory.getDOMCounters');
        };
        const timings = await page.evaluate(async () => {
            let samples = [];
            for (let i = 0; i < 120; i++) {
                const t = performance.now();
                document.querySelector('[data-a="tab:' + (i % 4) + '"]').click();
                view.getBoundingClientRect();
                samples.push(performance.now() - t);
                if (i % 10 === 9) await new Promise((r) => requestAnimationFrame(r));
            }
            return samples.sort((a, b) => a - b)[113];
        });
        console.log('p95 render + layout, 120 tabs (ms)', timings);
        await click('tab:0');
        await wait(450);
        for (let group = 0; group < 3; group++) {
            await page.evaluate(async () => {
                for (let i = 0; i < 10; i++) {
                    document.querySelector('[data-peer="' + (i % 2 ? 1 : 2) + '"]').click();
                    await new Promise((r) => setTimeout(r, 400));
                }
            });
            await wait(300);
            console.log('after ' + (group + 1) * 10 + ' switches', await count());
        }
        assert.equal(await page.evaluate(() => logs.length), 50);
        assert.deepEqual(errors, []);
        console.log('STRESS PASS');
    } finally {
        await browser.close();
    }
})().catch((e) => {
    console.error(e);
    process.exitCode = 1;
});
