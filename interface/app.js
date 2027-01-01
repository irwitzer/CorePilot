'use strict';
// State is intentionally ephemeral. No pairing, accounts or network access.
const $ = (s) => document.querySelector(s),
    view = $('#view'),
    sheet = $('#sheet'),
    phone = $('#phone');
const paths = {
    home: 'M3 10 12 3l9 7v10a1 1 0 0 1-1 1h-5v-7H9v7H4a1 1 0 0 1-1-1Z',
    sound: 'M3 10v4m4-8v12m5-15v18m5-15v12m4-8v4',
    gear: 'M10 3V1.8h4V4l3 1.6 2-1 2.2 3.6-2 1.6v4.4l2 1.6-2.2 3.6-2-1L14 20v2h-4v-2l-3-1.6-2 1-2.2-3.6 2-1.6V9.8l-2-1.6L5 4.6l2 1L10 4ZM15.5 12a3.5 3.5 0 1 1-7 0 3.5 3.5 0 1 1 7 0',
    devices: 'M12 17H4a2 2 0 0 1-2-2V5a1 1 0 0 1 1-1h15v3M5 20h6M15 9h7v12h-7z',
    phone: 'M7 2h10q1 0 1 2v16q0 2-1 2H7q-1 0-1-2V4q0-2 1-2M11 19h2',
    laptop: 'M4 16V5h16v11M2 17h20l-1 2H3Z',
    tablet: 'M5 2h14q1 0 1 2v16q0 2-1 2H5q-1 0-1-2V4q0-2 1-2M11 19h2',
    pc: 'M2 4h20v13H2ZM12 17v4M8 21h8',
    tv: 'M2 5h20v13H2ZM7 18l-2 3m12-3 2 3',
    phones: 'M3 13v-2a9 9 0 0 1 18 0v2M3 13h4v8H5a2 2 0 0 1-2-2Zm18 0h-4v8h2a2 2 0 0 0 2-2Z',
    speaker: 'M5 3h14v18H5zM16 14a4 4 0 1 0-8 0 4 4 0 1 0 8 0M11 7h2',
    pin: 'M9 4h6l-1 7 3 3v1H7v-1l3-3zM12 15v6M7 4h10',
    down: 'm6 9 6 6 6-6',
    next: 'm9 6 6 6-6 6',
    back: 'm15 6-6 6 6 6',
    close: 'M6 6l12 12M6 18 18 6',
    plus: 'M4 12h16M12 4v16',
    check: 'm4 12 5 5L20 6',
    anc: 'M3 10v4m4-7v10m5-14v18m5-14v10m4-7v4M3 21 21 3',
    normal: 'M2 12h3l3-6 5 12 3-6h6',
    clear: 'M3 6q6 6 0 12m4-14q7 8 0 16M21 6q-6 6 0 12m-4-14q-7 8 0 16',
    wind: 'M2 9h12a3 3 0 1 0-3-3M2 13h17a2.5 2.5 0 1 0-2.5-2.5M4 17h8a2 2 0 1 1-2 2',
    tune: 'M3 6h5m5 0h8M3 12h11m5 0h2M3 18h3m5 0h10M8 4h5v4H8zM14 10h5v4h-5zM6 16h5v4H6z',
    move: 'M2 12h20M6 8l-4 4 4 4m12-8 4 4-4 4',
    moon: 'M20 15A9 9 0 0 1 9 3a9 9 0 1 0 11 12',
    sun: 'M17 12a5 5 0 1 1-10 0 5 5 0 1 1 10 0M12 1v2m0 18v2M1 12h2m18 0h2M4 4l1 1m14 14 1 1M4 20l1-1M19 5l1-1',
    reset: 'M4 9a9 9 0 1 1 1 9M4 4v5h5',
    clock: 'M21 12a9 9 0 1 1-18 0 9 9 0 1 1 18 0M12 7v5l3 2',
    info: 'M21 12a9 9 0 1 1-18 0 9 9 0 1 1 18 0M12 11v5m0-9v.5',
    edit: 'M4 16 17 3l4 4L8 20l-5 1ZM14 6l4 4',
    trash: 'M3 6h18M6 6l1 15h10l1-15M9 6V3h6v3m-5 4v7m4-7v7',
    focus: 'M3 8V3h5m8 0h5v5M3 16v5h5m8 0h5v-5M9 12l2 2 4-4',
    run: 'm4 14 4-1 3-5 4 4 5 1m-9-3-1 5 6 2 1 4M9 17l-5 4M16 5a2 2 0 1 1-4 0 2 2 0 1 1 4 0',
    bell: 'M4 18h16l-2-4V9a6 6 0 0 0-12 0v5ZM10 21h4',
    transfer: 'M7 3v17m-4-4 4 4 4-4M17 21V4m-4 4 4-4 4 4',
    bt: 'm6 6 12 12-6 4V2l6 4L6 18',
    tap: 'M9 13V5a2 2 0 0 1 4 0v6q8-1 7 5l-2 5H9l-5-7q0-3 5-1ZM6 7a6 6 0 0 1 10-5',
    music: 'M9 18V5l11-2v13M9 18a3 2.5 0 1 1-6 0 3 2.5 0 1 1 6 0m11-2a3 2.5 0 1 1-6 0 3 2.5 0 1 1 6 0',
    power: 'M12 2v9M6 5a9 9 0 1 0 12 0',
    case: 'M3 7q0-2 3-2h12q3 0 3 2v8q0 4-5 4H8q-5 0-5-4ZM3 10h18m-10 4h2',
    list: 'M4 6h16M4 12h16M4 18h16',
    star: 'm12 2 3 6 7 1-5 5 1 7-6-3-6 3 1-7-5-5 7-1Z',
};
const I = (k, n = 21) =>
    `<svg aria-hidden="true" width="${n}" height="${n}" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="${paths[k]}"/></svg>`;
const esc = (v) =>
    String(v)
        .replaceAll('&', '&amp;')
        .replaceAll('<', '&lt;')
        .replaceAll('>', '&gt;')
        .replaceAll('"', '&quot;');
const B = (a, html, cls = '', attrs = '') =>
    `<button type="button" class="${cls}" data-a="${a}" ${attrs}>${html}</button>`;
const icon = (a, i, title) => B(a, I(i), 'icon', `aria-label="${esc(title)}" title="${esc(title)}"`);
const tile = (i, c = '') => `<span class="tile ${c}">${I(i)}</span>`;
const copy = (t, d = '') =>
    `<span class="copy"><strong>${esc(t)}</strong>${d ? `<small>${esc(d)}</small>` : ''}</span>`;
const row = (a, i, t, v = '', d = '') =>
    B(
        a,
        (i ? tile(i) : '') + copy(t, d) + (v ? `<span class="val">${esc(v)}</span>` : '') + I('next', 16),
        'row'
    );
const toggle = (a, t, on, i = '', d = '') =>
    B(
        a,
        (i ? tile(i) : '') + copy(t, d) + `<span class="switch ${on ? 'yes' : ''}"></span>`,
        'row',
        `role="switch" aria-checked="${on}"`
    );
const card = (html, pad = false) => `<section class="card ${pad ? 'pad' : ''}">${html}</section>`;
const note = (t) => `<p class="note">${esc(t)}</p>`;
const label = (t) => `<h3 class="label">${esc(t)}</h3>`;
const seg = (a, items, v, icons = []) =>
    `<div class="seg ${icons.length ? 'modes' : ''}">${items.map((t, i) => B(a + ':' + i, (icons[i] ? I(icons[i], 23) : '') + esc(t), i === v ? 'on' : '', `aria-pressed="${i === v}"`)).join('')}</div>`;
const title = (t, action = '') => `<header class="top"><h1>${t}</h1>${action}</header>`;
const link = (a, t, more = '') => B(a, `<h2>${t}</h2>` + more + I('next', 17), 'heading');
const photo = 'Sport-X20-Graphit.webp';
const modes = ['ANC', 'Normal', 'Transparenz'],
    modeIcons = ['anc', 'normal', 'clear'];
const presetNames = [
    'Signature',
    'Akustik',
    'Bass +',
    'Bass −',
    'Klassik',
    'Podcast',
    'Dance',
    'Deep',
    'Electronic',
    'Flat',
    'Hip-Hop',
    'Jazz',
    'Latin',
    'Lounge',
    'Piano',
    'Pop',
    'R&B',
    'Rock',
    'Kleine Boxen',
    'Sprache',
    'Höhen +',
    'Höhen −',
];
const initialPeers = ['Handy', 'Laptop', 'Tablet', 'PC', 'TV'],
    peerIcons = ['phone', 'laptop', 'tablet', 'pc', 'tv'];
const profileIcons = ['focus', 'run', 'moon', 'music'];
const names = ['Fokus', 'Sport', 'Abends'];
function output(name, model, box = false) {
    return {
        name,
        model,
        box,
        connected: true,
        multi: true,
        peers: [...initialPeers],
        icons: [...peerIcons],
        pin: 0,
        other: 1,
        mode: 0,
        anc: 0,
        strength: 1,
        wind: false,
        transparent: 0,
        surround: false,
        tone: true,
        eq: 0,
        bands: [...curves[0]],
        custom: [],
        volume: 52,
        power: 2,
        ear: 0,
        keys: [
            ['Leiser', 'Zurück', 'Klangmodus'],
            ['Lauter', 'Weiter', 'Klangmodus'],
        ],
        cycle: [true, false, true],
        profiles: names.map((name, i) => ({
            name,
            icon: profileIcons[i],
            mode: [0, 2, 1][i],
            bands: [...curves[[0, 2, 4][i]]],
            eq: [0, 2, 4][i],
            wind: i === 1,
            fields: [!box, true, !box],
        })),
        active: -1,
        slots: [0, 1],
        metrics: [1, 2],
        legacy: true,
    };
}
let devices,
    d,
    tab = 0,
    config,
    delayIndex = 1,
    fail = false,
    flight = null,
    timer,
    toastTimer,
    undo,
    drag,
    modal,
    returnFocus,
    logs = [];
const startKey = 'corepilot.start';
function readStart() {
    try {
        const value = Number(localStorage.getItem(startKey));
        return [1, 2].includes(value) ? value : 0;
    } catch {
        return 0;
    }
}
let startTab = readStart();
function reset() {
    devices = [
        output('Sport X20', 'Sport X20'),
        output('X20 · Training', 'Sport X20'),
        output('Wohnzimmer', 'Motion+', true),
    ];
    devices[1].other = 2;
    devices[1].mode = 2;
    devices[1].eq = 2;
    devices[1].bands = [...curves[2]];
    d = devices[0];
    config = { auto: true, dark: false, alt: false, reduce: false, notify: true, logging: true };
    tab = 0;
    delayIndex = 1;
    fail = false;
    logs = [];
    flight = null;
    clearTimeout(timer);
    hideToast();
}
const eqName = () =>
    presetNames[d.eq] ||
    d.custom.find((c) => c.bands.every((n, i) => n === d.bands[i]))?.name ||
    'Eigene Kurve';
const visual = (device, cls = 'mini') =>
    device.model === 'Life Q30'
        ? `<svg class="${cls} box" viewBox="0 0 220 145"><path d="M47 100C12 -17 208 -17 173 100" fill="none" stroke="#1b273b" stroke-width="16"/><path d="M45 80C34 -9 186 -9 175 80" fill="none" stroke="#546986" stroke-width="4"/>${[-1, 1].map((n) => `<g transform="translate(${110 + n * 62},100) rotate(${n * 12})"><rect x="-24" y="-35" width="48" height="73" rx="20" fill="#121d32"/><rect x="-20" y="-31" width="40" height="60" rx="17" fill="#2d405d"/><circle r="12" fill="#1c2a3c" stroke="#647fa6"/></g>`).join('')}</svg>`
        : device.box
          ? `<svg class="${cls} box" viewBox="0 0 260 130" aria-label="Bluetooth-Box"><defs><pattern id="mesh" patternUnits="userSpaceOnUse" width="4" height="4"><circle cx="2" cy="2" r="1.3" fill="#080f18"/></pattern></defs><rect x="7" y="24" width="246" height="92" rx="39" fill="#152233"/><rect x="10" y="18" width="240" height="90" rx="39" fill="#42516a"/><rect x="16" y="24" width="228" height="80" rx="35" fill="url(#mesh)"/><rect x="110" y="59" width="40" height="8" rx="4" fill="#8feaff"/></svg>`
          : `<img alt="" class="${cls}" draggable="false" src="${photo}">`;
const wave = `<svg class="waves" viewBox="0 0 400 180" preserveAspectRatio="none" aria-hidden="true">${Array.from({ length: 16 }, (_, i) => `<path d="M-5 ${45 + i * 5} C 90 ${190 - i * 6} 105 ${-60 + i * 7} 210 ${80 + i * 2} S 345 ${180 - i * 7} 405 ${36 + i * 5}" fill="none" stroke="currentColor" stroke-width=".85"/>`).join('')}</svg>`;
function battery() {
    const values = d.box
        ? [85]
        : d.model === 'Life Q30'
          ? [80]
          : devices.indexOf(d) === 1
            ? [65, 60, 35]
            : [95, 90, 75];
    return `<div class="battery">${values.map((v, i) => B('info', (values.length === 1 ? 'Akku' : i === 2 ? I('case', 16) : ['L', 'R'][i]) + `<span class="bat"><b style="width:${v}%"></b></span>${v} %`)).join('')}</div>`;
}
function rail() {
    return (
        '<div id="rail">' +
        card(
            link(
                'connections',
                'Multipoint',
                `<span class="count">${d.multi ? (d.other < 0 ? 1 : 2) + ' / 2' : 'Aus'}</span>`
            ) +
                (!d.multi
                    ? B('multi', 'Zweites Gerät aktivieren', 'secondary space')
                    : `<div class="rail">${d.peers
                          .map((name, i) => {
                              const fixed = i === d.pin,
                                  active = i === d.other,
                                  pending = flight?.target === i;
                              return name
                                  ? B(
                                        'peer:' + i,
                                        `<span class="disc">${I(d.icons[i], 26)}${fixed || active ? `<span class="badge">${I(fixed ? 'pin' : 'phones', 14)}</span>` : ''}</span><span class="cut">${esc(name)}</span>`,
                                        `peer ${fixed ? 'fixed' : active ? 'live' : ''} ${pending ? 'pending' : ''}`,
                                        `data-peer="${i}" aria-label="${esc(name)}${fixed ? ', fixiert' : active ? ', verbunden' : pending ? ', verbindet' : ''}" title="${esc(name)}"`
                                    )
                                  : B('restore:' + i, I('plus') + 'Neu', 'peer');
                          })
                          .join(
                              ''
                          )}</div><div class="hint" role="status">${flight ? I('bt', 16) + ' Verbinde mit ' + esc(d.peers[flight.target]) + ' …' : I('move', 16) + (d.other < 0 ? 'Zweites Gerät auswählen' : 'Kopfhörer ziehen oder Ziel antippen')}</div>`),
            true
        ) +
        '</div>'
    );
}
function graph(values, full = false) {
    let points = values.map((v, i) => [i * 40 + 10, 60 - v * 4]);
    const line = points
        .map(([x, y], i) => (i ? `C${x - 20} ${points[i - 1][1]} ${x - 20} ${y} ${x} ${y}` : `M${x} ${y}`))
        .join(' ');
    return `<svg class="chart" viewBox="0 0 300 120" preserveAspectRatio="none" aria-hidden="true"><path d="M0 60H300" stroke="currentColor" opacity=".18"/><path d="${line}V120H10Z" fill="currentColor" opacity=".08"/><path d="${line}" fill="none" stroke="currentColor" stroke-width="${full ? 3 : 7}" stroke-linecap="round"/>${full ? points.map(([x, y]) => `<circle cx="${x}" cy="${y}" r="5" fill="var(--paper)" stroke="currentColor" stroke-width="3"/>`).join('') : ''}</svg>`;
}
const modeBar = () => seg('mode', modes, d.mode, modeIcons);
function home() {
    return (
        `<div class="hero"><div class="top"><div class="fill">${B('switch', `<span class="cut">${esc(d.name)}</span>` + I('down'), 'title')}<div class="online"><span class="dot"></span>${d.connected ? 'Verbunden' : 'Getrennt'} · ${esc(d.peers[d.pin])}</div></div>${icon('settings', 'gear', 'Geräteeinstellungen')}</div>${wave}<div class="art">${visual(d, 'product')}</div>${d.connected ? battery() : B('reconnect', 'Erneut verbinden', 'primary')}</div>` +
        (d.connected
            ? rail() +
              (d.box
                  ? card(`<h2>Lautstärke</h2>` + slider('volume', d.volume), true)
                  : card(link('ambient', 'Geräuschsteuerung') + modeBar(), true)) +
              `<div class="between space" style="padding:0 5px"><h2>Schnellprofile</h2>${B('profiles', 'Bearbeiten', 'text')}</div><div class="profiles">${d.profiles.map((p, i) => B('apply:' + i, I(p.icon, 18) + esc(p.name), i === d.active ? 'on' : '')).join('')}${B('addprofile', I('plus', 18), '', 'aria-label="Neues Profil"')}</div>` +
              card(
                  B(
                      'tab:1',
                      tile('tune') +
                          copy('Equalizer', eqName()) +
                          `<span class="equalMini">${graph(d.bands)}</span>` +
                          I('next', 16),
                      'row'
                  ) + (!d.box ? row('keys', 'tap', 'Tastenbelegung') : '')
              )
            : card(
                  row('tab:2', 'devices', 'Anderes Gerät auswählen') +
                      row('info', 'info', 'Geräteinformationen')
              ))
    );
}

const slider = (key, v) =>
    `<div class="flex space"><input type="range" min="0" max="100" value="${v}" data-value="${key}" aria-label="${key === 'strength' ? 'ANC-Stärke' : 'Lautstärke'}"><output>${v}%</output></div>`;
function sound() {
    if (!d.connected) return title('Klang') + B('reconnect', 'Gerät verbinden', 'primary space');
    const presets = presetNames
        .map((name, i) => B('eq:' + i, graph(curves[i]) + name, d.eq === i ? 'on' : ''))
        .join('');
    return (
        title('Klang', icon('transfer', 'transfer', 'Profile übertragen')) +
        (!d.box ? card(link('ambient', 'Geräuschsteuerung') + modeBar(), true) : '') +
        card(
            `<div class="between"><h2>Equalizer</h2>${B('flat', I('reset', 16) + ' Neutral', 'text')}</div><div class="note cut" id="eqName">${esc(eqName())} · dB</div><div id="chart">${graph(d.bands, true)}</div><div class="bands">${['100', '200', '400', '800', '1,6k', '3,2k', '6,4k', '12,8k'].map((hz, i) => `<label><output>${d.bands[i]}</output><input data-band="${i}" aria-label="${hz} Hz" type="range" min="-12" max="13.4" step=".1" value="${d.bands[i]}">${hz}</label>`).join('')}</div>` +
                B('saveeq', 'Kurve speichern', 'secondary'),
            true
        ) +
        card(toggle('surround', '3D-Sound', d.surround, 'sound')) +
        (d.custom.length
            ? label('Eigene Profile') +
              card(
                  d.custom
                      .map(
                          (c, i) =>
                              `<div class="item">${B('custom:' + i, copy(c.name) + `<span class="equalMini">${graph(c.bands)}</span>`, 'row')}${icon('deleteeq:' + i, 'trash', 'Löschen')}</div>`
                      )
                      .join('')
              )
            : '') +
        label('Klangvoreinstellungen') +
        `<div class="grid">${presets}</div>`
    );
}
function deviceList() {
    return card(
        devices
            .map(
                (dev, i) =>
                    `<div class="item">${B('select:' + i, visual(dev) + copy(dev.name, dev.model + ' · ' + (dev.connected ? (dev === d ? 'Aktiv' : 'Gespeichert') : 'Getrennt')) + (d === dev ? I('check') : ' '), 'row')}${icon('rename:' + i, 'edit', 'Name ändern')}</div>`
            )
            .join('')
    );
}
function library() {
    return (
        title('Meine Geräte', icon('add', 'plus', 'Gerät hinzufügen')) +
        deviceList() +
        B('add', I('plus', 18) + ' Gerät hinzufügen', 'secondary space') +
        label('Aktiv · ' + esc(d.name)) +
        card(
            row('info', 'info', 'Geräteinformationen') +
                row('settings', 'gear', 'Geräteeinstellungen') +
                (d.connected
                    ? row('connections', 'devices', 'Multipoint', d.multi ? 'Ein' : 'Aus') +
                      row('disconnect', 'power', 'Steuerverbindung trennen')
                    : row('reconnect', 'bt', 'Erneut verbinden'))
        ) +
        note('Beim Wechsel bleibt jedes Gerät mit seinen eigenen Einstellungen gespeichert.')
    );
}
function options() {
    return (
        title('Mehr') +
        card('<h3>Startansicht</h3><div class="space">' +
            seg('start', ['Übersicht', 'Klang', 'Geräte'], startTab) +
            '</div><p>Gilt ab dem nächsten App-Start.</p>') +
        label('Steuerung') +
        card(
            (!d.box ? row('keys', 'tap', 'Tastenbelegung') : '') +
                row('profiles', 'star', 'Schnellprofile') +
                row('notification', 'bell', 'Benachrichtigung') +
                row('transfer', 'transfer', 'Equalizer-Profile')
        ) +
        label('App') +
        card(
            toggle('auto', 'Automatisch verbinden', config.auto, 'bt') +
                toggle('dark', 'Dunkles Design', config.dark, 'moon') +
                toggle('alt', 'Violetter Akzent', config.alt, 'sun') +
                toggle('reduce', 'Bewegung reduzieren', config.reduce, 'move')
        ) +
        label('Testumgebung') +
        card(
            row('intro', 'bt', 'Ersteinrichtung testen') +
                row('sim', 'devices', 'Verbindung simulieren') +
                row('log', 'list', 'Ereignisprotokoll', logs.length + ' Einträge') +
                row('about', 'info', 'Über OwlSwitch') +
                row('reset', 'reset', 'Demo zurücksetzen')
        )
    );
}
const speed = () => seg('delay', ['Sofort', 'Normal', 'Langsam'], delayIndex);
function guide() {
    const texts = [
        [
            'Schnell wechseln',
            'Zieh den Kopfhörer vom aktiven Gerät auf ein anderes Ziel. Ein Klick reicht auch. Das angeheftete Gerät bleibt verbunden.',
        ],
        [
            'Dein Klang',
            'Verschiebe die acht Regler oder probiere eine der Klangkurven aus. Speichere deinen Favoriten als eigenes Profil.',
        ],
        [
            'Deine Geräte',
            'Wechsle zwischen den beiden X20-Paaren und der Box. Das Stiftsymbol gibt jedem Gerät einen eigenen Namen.',
        ],
        [
            'Feinabstimmung',
            'Belege die Tasten, stelle deine Benachrichtigung zusammen oder teste die Oberfläche im Dunkelmodus.',
        ],
    ];
    let [headline, info] = texts[tab];
    if (!d.connected) {
        headline = 'Verbindung getrennt';
        info = 'Verbinde dein Gerät erneut oder wähle unter Geräte ein anderes aus.';
    } else if (!d.multi && tab === 0) {
        headline = 'Ein Gerät aktiv';
        info = 'Schalte Multipoint ein, um ein zweites Gerät auszuwählen.';
    }
    $('#guide').innerHTML =
        `<h1>${headline}</h1><p>${info}</p><div class="preview">${[d.pin, flight?.target ?? d.other].map((n, i) => `<div class="flex">${tile(d.icons[n] || 'plus', i ? '' : 'good')}${copy(d.connected ? d.peers[n] || 'Frei' : 'Getrennt', i ? (flight ? 'Warte auf Bestätigung …' : d.other < 0 ? 'Zweite Verbindung' : 'Zweite Verbindung') : 'Hauptverbindung')}${I(i ? 'phones' : 'pin', 18)}</div>`).join('')}</div>`;
    $('#controls').innerHTML =
        `<div class="between"><h3>Verbindungsdauer</h3>${B('sim', I('info', 17), 'text', 'aria-label="Simulation erklären"')}</div>` +
        speed() +
        toggle('fail', 'Nächster Wechsel scheitert', fail) +
        toggle('dark', 'Dunkles Design', config.dark) +
        B('reset', I('reset', 16) + ' Demo zurücksetzen', 'text');
}
function draw(fresh = false) {
    const y = fresh ? 0 : view.scrollTop,
        offset = fresh ? 0 : $('.profiles')?.scrollLeft;
    document.body.className = ['dark', 'alt', 'reduce'].filter((k) => config[k]).join(' ');
    view.innerHTML = `<div class="${fresh && view.firstChild ? 'page' : ''}">${[home, sound, library, options][tab]()}</div>`;
    view.scrollTop = y;
    if (offset && $('.profiles')) $('.profiles').scrollLeft = offset;
    $('#nav').innerHTML = ['Übersicht', 'Klang', 'Geräte', 'Mehr']
        .map((t, i) =>
            B(
                'tab:' + i,
                `<i>${I(['home', 'sound', 'devices', 'list'][i])}</i>${t}`,
                tab === i ? 'on' : '',
                tab === i ? 'aria-current="page"' : ''
            )
        )
        .join('');
    guide();
}
function hideToast() {
    clearTimeout(toastTimer);
    $('#toast').innerHTML = '';
    undo = null;
}
function toast(msg, fn, action = 'Rückgängig') {
    hideToast();
    undo = fn;
    $('#toast').innerHTML = `<span>${esc(msg)}</span>` + (fn ? B('undo', action) : '');
    toastTimer = setTimeout(hideToast, fn ? 4600 : 2100);
}
function log(msg) {
    if (config.logging) {
        logs.unshift(new Date().toLocaleTimeString('de-DE') + ' · ' + msg);
        logs.length = Math.min(50, logs.length);
    }
}
function dismiss() {
    if (sheet.classList.contains('closing')) return;
    if (config.reduce || matchMedia('(prefers-reduced-motion: reduce)').matches) {
        closeSheet();
        return;
    }
    sheet.classList.add('closing');
    const animation = sheet.animate(
        [
            { transform: sheet.style.transform || 'translateY(0)' },
            { transform: 'translateY(80px)', opacity: 0 },
        ],
        { duration: 130, easing: 'ease-in' }
    );
    animation.onfinish = closeSheet;
}
function closeSheet() {
    sheet.classList.remove('closing');
    sheet.style.transform = '';
    sheet.close();
    modal = null;
    view.inert = false;
    $('#nav').inert = false;
    document.querySelector('aside').inert = false;
    if (returnFocus?.isConnected) returnFocus.focus({ preventScroll: true });
}
function panel(name, html, refresh = false) {
    if (!sheet.open) {
        returnFocus = document.activeElement;
        sheet.show();
    }
    const y = refresh ? sheet.scrollTop : 0;
    hideToast();
    view.inert = true;
    $('#nav').inert = true;
    document.querySelector('aside').inert = true;
    sheet.innerHTML =
        `<section class="handle" aria-hidden="true"></section><div class="between"><h2 id="heading">${esc(name)}</h2>${icon('close', 'close', 'Schließen')}</div>` +
        html;
    sheet.scrollTop = y;
    (sheet.querySelector('[autofocus]') || sheet.querySelector('button')).focus({ preventScroll: true });
}
function ask(t, desc, action, fn) {
    modal = fn;
    panel(t, note(desc) + B('confirm', action, 'primary space') + B('close', 'Abbrechen', 'secondary space'));
}
function field(t, initial, fn) {
    modal = () => {
        const v = $('#name').value.trim();
        if (!v) {
            $('#name').focus();
            return;
        }
        closeSheet();
        fn(v);
    };
    panel(
        t,
        `<input id="name" autofocus maxlength="26" aria-label="Name" placeholder="Name" value="${esc(initial)}">` +
            B('submit', 'Speichern', 'primary space')
    );
    $('#name').select();
}
function pick(t, values, current, fn) {
    modal = fn;
    panel(
        t,
        card(
            values
                .map((v, i) => B('choice:' + i, copy(v) + (current === i ? I('check') : ''), 'row'))
                .join('')
        )
    );
}
function settings() {
    panel(
        d.name,
        card(
            row('rename:' + devices.indexOf(d), 'edit', 'Gerätename', d.name) +
                row('info', 'info', 'Akkus & Geräteinfo') +
                (!d.box ? row('keys', 'tap', 'Tastenbelegung') : '') +
                row('power', 'clock', 'Abschaltautomatik', powerLabels[d.power]) +
                toggle('tone', 'Bestätigungstöne', d.tone, 'music')
        ) +
            card(
                row('notification', 'bell', 'Benachrichtigung') + row('profiles', 'star', 'Schnellprofile')
            ) +
            B(
                d.connected ? 'disconnect' : 'reconnect',
                d.connected ? 'Steuerverbindung trennen' : 'Erneut verbinden',
                'secondary space'
            ) +
            (devices.length > 1 ? B('remove', 'Aus der App entfernen', 'text danger space') : '')
    );
}
const powerLabels = ['10 min', '20 min', '30 min', '60 min', 'Aus'];
function connections(refresh = false) {
    panel(
        'Multipoint',
        card(toggle('multi', 'Zwei Verbindungen', d.multi, 'devices')) +
            note('Die Stecknadel schützt ein Gerät beim Wechsel. Tippe auf einen Namen, um ihn zu ändern.') +
            label('Meine Audioquellen') +
            card(
                d.peers
                    .map((p, i) =>
                        p
                            ? `<div class="item">${B('alias:' + i, tile(d.icons[i]) + copy(p, i === d.pin ? 'Fixiert' : i === d.other ? 'Verbunden' : 'Gespeichert'), 'row')}<div class="dots">${i === d.pin ? I('pin', 18) : i === d.other ? icon('pin:' + i, 'pin', 'Als Hauptgerät fixieren') + icon('drop', 'power', 'Trennen') : icon('peer:' + i, 'bt', 'Verbinden') + icon('forget:' + i, 'trash', 'Vergessen')}</div></div>`
                            : row('restore:' + i, 'plus', 'Gerät hinzufügen', initialPeers[i])
                    )
                    .join('')
            ) +
            note(
                'Um das Hauptgerät zu ändern, verbinde zuerst das neue Ziel und tippe dann auf dessen Stecknadel.'
            ),
        refresh
    );
}
function ambient() {
    panel(
        'Geräuschsteuerung',
        card(modeBar(), true) +
            (d.mode === 0
                ? card(
                      `<h3>Geräuschunterdrückung</h3><div class="space">${seg('anc', ['Adaptiv', 'Manuell'], d.anc)}</div>` +
                          (d.anc
                              ? label('Stärke') + seg('strength', ['Leicht', 'Mittel', 'Stark'], d.strength)
                              : note('Umgebungsgeräusch · Mittel. Die Stärke passt sich automatisch an.')),
                      true
                  )
                : d.mode === 2
                  ? card(seg('transparent', ['Umgebung', 'Stimmen'], d.transparent), true)
                  : note('Die aktive Geräuschunterdrückung ist ausgeschaltet.')) +
            card(toggle('wind', 'Windgeräusche reduzieren', d.wind, 'wind', 'Aktuell kein Wind erkannt')) +
            note('Die Demo zeigt die Bedienung. Die Audioausgabe bleibt unverändert.'),
        true
    );
}
function keys() {
    panel(
        'Tastenbelegung',
        seg('ear', ['Links', 'Rechts'], d.ear) +
            label('Am Ohr') +
            card(
                ['Einmal drücken', 'Zweimal drücken', 'Gedrückt halten']
                    .map((t, i) => row('key:' + i, 'tap', t, d.keys[d.ear][i]))
                    .join('')
            ) +
            label('Wechsel der Klangmodi') +
            card(modes.map((t, i) => toggle('cycle:' + i, t, d.cycle[i], modeIcons[i])).join('')) +
            note('Mindestens zwei Modi für die Taste „Klangmodus“ auswählen.'),
        true
    );
}
function profiles() {
    panel(
        'Schnellprofile',
        card(
            d.profiles
                .map(
                    (p, i) =>
                        `<div class="item">${B(
                            'apply:' + i,
                            tile(p.icon) +
                                copy(
                                    p.name,
                                    p.fields
                                        .map((on, j) =>
                                            on
                                                ? [
                                                      modes[p.mode],
                                                      presetNames[p.eq] || 'Eigene Kurve',
                                                      'Windschutz',
                                                  ][j]
                                                : null
                                        )
                                        .filter(Boolean)
                                        .join(' · ')
                                ),
                            'row'
                        )}${icon('profile:' + i, 'edit', 'Profil bearbeiten')}</div>`
                )
                .join('')
        ) +
            B('addprofile', I('plus') + ' Aktuellen Klang speichern', 'primary space') +
            note(
                'Tippe auf ein Profil, um es zu aktivieren. Über den Stift wählst du die gespeicherten Funktionen.'
            )
    );
}
function profile(i) {
    const p = d.profiles[i];
    panel(
        p.name,
        card(row('profilename:' + i, 'edit', 'Name', p.name) + row('profileicon:' + i, p.icon, 'Symbol')) +
            label('Beim Aktivieren übernehmen') +
            card(
                ['Klangmodus', 'Equalizer', 'Windschutz']
                    .map((t, j) =>
                        d.box && j !== 1
                            ? ''
                            : toggle(
                                  'include:' + i + ':' + j,
                                  t,
                                  p.fields[j],
                                  ['anc', 'tune', 'wind'][j],
                                  [modes[p.mode], presetNames[p.eq] || 'Eigene Kurve', p.wind ? 'An' : 'Aus'][
                                      j
                                  ]
                              )
                    )
                    .join('')
            ) +
            B('update:' + i, 'Aktuelle Werte übernehmen', 'secondary space') +
            B('profiles', 'Fertig', 'primary space') +
            B('deleteprofile:' + i, 'Profil löschen', 'text danger space'),
        true
    );
}
const metrics = ['Aus', 'Akkustand', 'Klangmodus', 'Equalizer', 'Multipoint'];
function notification() {
    panel(
        'Benachrichtigung',
        card(toggle('notify', 'Status anzeigen', config.notify, 'bell')) +
            (config.notify
                ? label('Vorschau') +
                  card(
                      `<h3>${esc(d.name)}</h3>` +
                          note(
                              d.metrics
                                  .map(
                                      (n) =>
                                          [
                                              '',
                                              'Akku ' +
                                                  (d.box
                                                      ? '85 %'
                                                      : d.model === 'Life Q30'
                                                        ? '80 %'
                                                        : d === devices[1]
                                                          ? '60 %'
                                                          : '90 %'),
                                              modes[d.mode],
                                              eqName(),
                                              d.multi ? 'Multipoint an' : 'Multipoint aus',
                                          ][n]
                                  )
                                  .filter(Boolean)
                                  .join(' · ')
                          ) +
                          `<div class="flex">${d.slots.map((n, i) => (d.profiles[n] ? B('apply:' + n, '#' + (i + 1) + ' ' + esc(d.profiles[n].name), 'text') : '')).join('')}</div>`,
                      true
                  ) +
                  label('Inhalt') +
                  card(
                      d.metrics
                          .map((n, i) => row('metric:' + i, 'info', 'Anzeige ' + (i + 1), metrics[n]))
                          .join('') +
                          d.slots
                              .map((n, i) =>
                                  row('slot:' + i, 'star', 'Profil ' + (i + 1), d.profiles[n]?.name || 'Leer')
                              )
                              .join('')
                  )
                : ''),
        true
    );
}
function transfer() {
    panel(
        'Equalizer-Profile',
        note('Übertrage eigene Kurven als JSON. Die Werte werden nur in dieser Demo gelesen.') +
            `<textarea class="space" id="json" aria-label="Profildaten" placeholder="JSON hier einfügen"></textarea><small role="alert" id="error" class="danger"></small>` +
            B('import', 'Profile importieren', 'primary space') +
            B('export', 'Eigene Profile exportieren', 'secondary space') +
            B(
                'legacy',
                d.legacy ? 'Altes Demoprofil übernehmen' : 'Demoprofil übernommen',
                'text space',
                d.legacy ? '' : 'disabled'
            )
    );
}
function simulation() {
    panel(
        'Simulation',
        label('Verbindungsdauer') +
            speed() +
            card(
                toggle('fail', 'Nächster Wechsel scheitert', fail, 'bt') + row('log', 'list', 'Ereignisse')
            ) +
            note(
                'Normal dauert etwa eine Sekunde, langsam drei. Bei einem Fehler bleibt die bisherige Verbindung erhalten. Das Smartphone und deine Kopfhörer werden nicht angesprochen.'
            ),
        true
    );
}

function animateSwitch(from, to) {
    if (config.reduce || matchMedia('(prefers-reduced-motion: reduce)').matches) return;
    const target = $('[data-peer="' + to + '"] .disc');
    if (!target) return;
    const r = target.getBoundingClientRect(),
        base = phone.getBoundingClientRect();
    const fly = document.createElement('span');
    fly.className = 'tile';
    fly.innerHTML = I('phones');
    fly.style.cssText =
        'position:absolute;z-index:5;pointer-events:none;border-radius:50%;box-shadow:0 6px 12px #112c6044;left:' +
        (r.left - base.left + r.width / 2 - 18) +
        'px;top:' +
        (r.top - base.top + r.height / 2 - 18) +
        'px';
    phone.append(fly);
    const dx = from ? from.left + from.width / 2 - r.left - r.width / 2 : 0;
    const a = fly.animate(
        [
            { transform: `translate(${dx}px,0)` },
            { transform: `translate(${dx / 2}px,-32px) scale(1.13)` },
            { transform: 'translate(0,0) scale(.65)', opacity: 0 },
        ],
        { duration: 315, easing: 'ease-in-out' }
    );
    a.onfinish = () => fly.remove();
}
function refreshLink() {
    const host = $('#rail');
    if (host) host.outerHTML = rail();
    guide();
}
function moveTo(i, fromDrag = false) {
    if (flight) return;
    if (!d.connected || !d.multi) {
        draw();
        return toast('Zuerst Gerät und Multipoint aktivieren.');
    }
    if (i === d.pin || i === d.other) return connections();
    if (!d.peers[i]) return;
    const prev = d.other,
        target = d.peers[i],
        failed = fail;
    const from = $('.peer.live .disc')?.getBoundingClientRect();
    hideToast();
    fail = false;
    flight = { target: i };
    log('Wechsel angefordert');
    refreshLink();
    if (!fromDrag) animateSwitch(from, i);
    timer = setTimeout(() => {
        flight = null;
        if (!failed) d.other = i;
        refreshLink();
        log(failed ? 'Ziel nicht erreichbar' : 'Zweite Verbindung bestätigt');
        if (failed) return toast(target + ' nicht erreichbar', () => moveTo(i), 'Erneut');
        if (!config.reduce && !matchMedia('(prefers-reduced-motion: reduce)').matches)
            $('.peer.live .badge')?.animate(
                [{ transform: 'scale(.55)' }, { transform: 'scale(1.25)' }, { transform: 'scale(1)' }],
                { duration: 245 }
            );
        toast(target + ' verbunden', () => (prev < 0 ? disconnectPeer() : moveTo(prev)));
    }, [350, 1000, 3000][delayIndex]);
}
function disconnectPeer() {
    d.other = -1;
    draw();
    log('Zweite Verbindung getrennt');
    toast('Zweite Verbindung getrennt');
}
function chooseDevice(dev) {
    d = dev;
    tab = 0;
    d.connected = true;
    draw(true);
    log('Ausgabegerät gewählt');
}
function saveProfile(name) {
    if (d.profiles.length >= 12) return toast('Maximal zwölf Schnellprofile');
    d.profiles.push({
        name,
        icon: 'music',
        eq: d.eq,
        bands: [...d.bands],
        mode: d.mode,
        wind: d.wind,
        fields: [!d.box, true, !d.box],
    });
    draw();
    profile(d.profiles.length - 1);
}
function setEq(values, n = -1) {
    d.bands = [...values];
    d.eq = n;
    d.active = -1;
    draw();
}
function addCurve(name, bands) {
    if (d.custom.length >= 32) return toast('Maximal 32 eigene Kurven');
    d.custom.push({ name, bands: [...bands] });
    draw();
    toast('Kurve gespeichert');
}
function addOutput(n) {
    const model = ['Sport X20', 'Motion+', 'Life Q30'][n];
    panel(
        'Gerät hinzufügen',
        note('Simulierte Suche nach Geräten in der Nähe. Bluetooth bleibt ausgeschaltet.') +
            card(row('found:' + n, n === 1 ? 'speaker' : 'phones', model, 'Demo koppeln')) +
            B('add', 'Anderes Modell', 'text space')
    );
}
function showLogs() {
    panel(
        'Ereignisprotokoll',
        card(toggle('logging', 'Ereignisse aufzeichnen', config.logging, 'list')) +
            note('Nur lokale Demoereignisse, maximal 50 Einträge. Keine Bluetooth-Daten.') +
            card(
                logs.length
                    ? logs.map((t) => `<div class="row">${esc(t)}</div>`).join('')
                    : note('Noch keine Ereignisse.'),
                true
            ) +
            B('copylog', 'Kopieren', 'secondary space') +
            B('clearlog', 'Leeren', 'text space')
    );
}
const actions = {
    close: dismiss,
    confirm: () => {
        let fn = modal;
        closeSheet();
        fn();
    },
    submit: () => modal(),
    choice: (i) => {
        let fn = modal;
        closeSheet();
        fn(i);
    },
    undo: () => {
        const fn = undo;
        hideToast();
        fn?.();
    },
    start: (i) => {
        startTab = i;
        draw();
        try {
            localStorage.setItem(startKey, String(i));
        } catch {
            toast('Speichern im Browser nicht möglich');
        }
    },
    tab: (i) => {
        tab = i;
        draw(true);
    },
    switch: () =>
        panel('Gerät wechseln', deviceList() + B('add', I('plus') + ' Gerät hinzufügen', 'secondary space')),
    select: (i) => chooseDevice(devices[i]),
    settings,
    ambient,
    keys,
    connections,
    profiles,
    profile,
    notification,
    transfer,
    sim: simulation,
    log: showLogs,
    info: () =>
        panel(
            'Geräteinformationen',
            `<div class="art">${visual(d)}</div>` +
                battery() +
                label('Beispieldaten') +
                card(
                    [
                        ['Name', d.name],
                        ['Modell', d.model],
                        ['Firmware', d.box ? '43.10' : '04.32'],
                        ['Seriennummer', 'DEMO–00' + (devices.indexOf(d) + 1)],
                        ['Status', d.connected ? 'Verbunden' : 'Getrennt'],
                    ]
                        .map(
                            ([a, b]) => `<div class="row">${copy(a)}<span class="val">${esc(b)}</span></div>`
                        )
                        .join('')
                )
        ),
    rename: (i) =>
        field('Gerätename', devices[i].name, (v) => {
            devices[i].name = v;
            draw();
        }),
    alias: (i) => editSource(i),
    peer: (i) => moveTo(i),
    pin: (i) => {
        d.other = d.pin;
        d.pin = i;
        draw();
        toast(d.peers[i] + ' fixiert');
    },
    drop: disconnectPeer,
    forget: (i) =>
        ask('Quelle vergessen?', d.peers[i] + ' wird aus der Demo entfernt.', 'Vergessen', () => {
            d.peers[i] = null;
            draw();
        }),
    restore: (i) => editSource(i),
    multi: () => {
        const set = () => {
            d.multi = !d.multi;
            d.other = -1;
            draw();
            log('Multipoint geändert');
        };
        if (d.multi && d.other >= 0)
            ask(
                'Multipoint ausschalten?',
                d.peers[d.other] + ' wird getrennt. ' + d.peers[d.pin] + ' bleibt verbunden.',
                'Ausschalten',
                set
            );
        else set();
    },
    disconnect: () =>
        ask(
            'Steuerverbindung trennen?',
            'Die App beendet die Steuerung. Deine gespeicherten Einstellungen bleiben erhalten.',
            'Trennen',
            () => {
                d.connected = false;
                tab = 0;
                log('Steuerung getrennt');
                draw(true);
            }
        ),
    reconnect: () => chooseDevice(d),
    remove: () =>
        ask(
            'Gerät entfernen?',
            d.name + ' und die zugehörigen Demoprofile werden entfernt.',
            'Entfernen',
            () => {
                devices.splice(devices.indexOf(d), 1);
                chooseDevice(devices[0]);
            }
        ),
    sourceicon: (n) => {
        sheet
            .querySelectorAll('[data-a^="sourceicon:"]')
            .forEach((el, j) => el.setAttribute('aria-pressed', String(n === j)));
    },
    intro: () =>
        panel(
            'Willkommen bei OwlSwitch',
            `<div class="art">${visual(devices[0])}</div>` +
                card(
                    copy(
                        'Geräte in der Nähe',
                        'Zum Finden und Steuern deiner Kopfhörer benötigt die Android-App Bluetooth. Hier wird die Freigabe nur simuliert.'
                    ),
                    true
                ) +
                B('allow', 'Zugriff erlauben', 'primary space') +
                B('deny', 'Nicht erlauben', 'secondary space') +
                B('add', 'Mit Demogerät starten', 'text space')
        ),
    allow: () =>
        panel(
            'Gerät einrichten',
            card(
                tile('bt') +
                    label('Bereit zum Koppeln') +
                    note('Wähle ein Modell und füge es deiner Geräteliste hinzu.'),
                true
            ) + B('add', 'Modell auswählen', 'primary space')
        ),
    deny: () =>
        panel(
            'Bluetooth nicht freigegeben',
            note('Ohne Freigabe kannst du alle Funktionen mit einem Demogerät ausprobieren.') +
                B('add', 'Demo ausprobieren', 'primary space') +
                B('intro', 'Zurück zur Freigabe', 'secondary space')
        ),
    add: () =>
        panel(
            'Gerät hinzufügen',
            `<input id="search" placeholder="Modell suchen" aria-label="Modell suchen">` +
                label('Simulierte Geräte') +
                card(
                    ['Sport X20', 'Motion+', 'Life Q30']
                        .map((m, i) =>
                            row(
                                'model:' + i,
                                i === 1 ? 'speaker' : 'phones',
                                m,
                                ['In-Ear', 'Lautsprecher', 'Over-Ear'][i]
                            )
                        )
                        .join('')
                ) +
                '<small id="empty"></small>'
        ),
    model: addOutput,
    found: (i) =>
        field('Dein Gerät', ['Sport X20', 'Motion+', 'Life Q30'][i], (v) => {
            if (devices.length >= 10) return toast('Maximal zehn Demogeräte');
            const dev = output(v, ['Sport X20', 'Motion+', 'Life Q30'][i], i === 1);
            devices.push(dev);
            chooseDevice(dev);
        }),
    mode: (i, j, inside) => {
        d.mode = i;
        d.active = -1;
        draw();
        if (inside) ambient();
    },
    strength: (i) => {
        d.strength = i;
        ambient();
    },
    anc: (i) => {
        d.anc = i;
        ambient();
    },
    transparent: (i) => {
        d.transparent = i;
        ambient();
    },
    wind: () => {
        d.wind = !d.wind;
        d.active = -1;
        draw();
        ambient();
    },
    surround: () => {
        d.surround = !d.surround;
        draw();
    },
    tone: () => {
        d.tone = !d.tone;
        settings();
    },
    power: () =>
        pick('Abschalten bei Inaktivität', powerLabels, d.power, (i) => {
            d.power = i;
            settings();
        }),
    ear: (i) => {
        d.ear = i;
        keys();
    },
    key: (i) => {
        const values = [
            'Aus',
            'Leiser',
            'Lauter',
            'Zurück',
            'Weiter',
            'Play / Pause',
            ...(i ? ['Klangmodus', 'Sprachassistent'] : []),
        ];
        pick('Tastenfunktion', values, values.indexOf(d.keys[d.ear][i]), (n) => {
            d.keys[d.ear][i] = values[n];
            keys();
        });
    },
    cycle: (i) => {
        if (d.cycle[i] && d.cycle.filter(Boolean).length === 2) {
            keys();
            return toast('Mindestens zwei Modi auswählen.');
        }
        d.cycle[i] = !d.cycle[i];
        keys();
    },
    eq: (i) => {
        setEq(curves[i], i);
        toast(presetNames[i] + ' aktiv');
    },
    flat: () => setEq(curves[9], 9),
    custom: (i) => setEq(d.custom[i].bands),
    saveeq: () =>
        field('Kurve speichern', 'Mein Klang ' + (d.custom.length + 1), (v) => {
            d.eq = -1;
            addCurve(v, d.bands);
        }),
    deleteeq: (i) =>
        ask('Kurve löschen?', d.custom[i].name, 'Löschen', () => {
            d.custom.splice(i, 1);
            draw();
        }),
    export: () => {
        const items = d.custom.length ? d.custom : [{ name: eqName(), bands: d.bands }];
        $('#json').value = JSON.stringify(items.map((c) => ({ name: c.name, volumeAdjustments: c.bands })));
        $('#json').select();
        $('#error').textContent = 'Markierte Daten mit Strg+C kopieren.';
    },
    import: () => {
        try {
            const rows = JSON.parse($('#json').value);
            if (
                !Array.isArray(rows) ||
                !rows.length ||
                rows.length + d.custom.length > 32 ||
                !rows.every(
                    (r) =>
                        typeof r.name === 'string' &&
                        r.name.trim() &&
                        r.name.length <= 26 &&
                        Array.isArray(r.volumeAdjustments) &&
                        r.volumeAdjustments.length === 8 &&
                        r.volumeAdjustments.every((v) => Number.isFinite(v) && v >= -12 && v <= 13.4)
                )
            )
                throw Error();
            d.custom.push(...rows.map((r) => ({ name: r.name, bands: r.volumeAdjustments })));
            closeSheet();
            tab = 1;
            draw(true);
            toast('Profile importiert');
        } catch {
            $('#error').textContent =
                'Prüfe das JSON. Jede Kurve braucht einen Namen und acht dB-Werte. Maximal 32 Profile.';
        }
    },
    legacy: () => {
        if (d.custom.length >= 32) return toast('Kurvenspeicher voll');
        d.legacy = false;
        tab = 1;
        addCurve('Archiv · Akustik', curves[1]);
    },
    apply: (i) => {
        const p = d.profiles[i];
        if (!d.connected) return toast('Zuerst Gerät verbinden');
        if (p.fields[0]) d.mode = p.mode;
        if (p.fields[1]) {
            d.eq = p.eq;
            d.bands = [...p.bands];
        }
        if (p.fields[2]) d.wind = p.wind;
        d.active = i;
        draw();
        toast(p.name + ' aktiviert');
    },
    addprofile: () => field('Neues Schnellprofil', '', saveProfile),
    profilename: (i) =>
        field('Profilname', d.profiles[i].name, (v) => {
            d.profiles[i].name = v;
            draw();
            profile(i);
        }),
    profileicon: (i) =>
        pick(
            'Symbol',
            ['Fokus', 'Sport', 'Nacht', 'Musik'],
            profileIcons.indexOf(d.profiles[i].icon),
            (v) => {
                d.profiles[i].icon = profileIcons[v];
                draw();
                profile(i);
            }
        ),
    include: (i, j) => {
        const a = d.profiles[i].fields;
        if (a[j] && a.filter(Boolean).length === 1) return toast('Eine Funktion muss aktiv bleiben.');
        a[j] = !a[j];
        d.active = -1;
        draw();
        profile(i);
    },
    update: (i) => {
        Object.assign(d.profiles[i], { eq: d.eq, bands: [...d.bands], mode: d.mode, wind: d.wind });
        draw();
        profile(i);
        toast('Werte übernommen');
    },
    deleteprofile: (i) =>
        ask('Profil löschen?', d.profiles[i].name, 'Löschen', () => {
            d.profiles.splice(i, 1);
            d.slots = d.slots.map((v) => (v === i ? -1 : v > i ? v - 1 : v));
            d.active = -1;
            draw();
            profiles();
        }),
    metric: (i) =>
        pick('Anzeige auswählen', metrics, d.metrics[i], (v) => {
            d.metrics[i] = v;
            notification();
        }),
    slot: (i) =>
        pick('Profil auswählen', ['Leer', ...d.profiles.map((p) => p.name)], d.slots[i] + 1, (v) => {
            d.slots[i] = v - 1;
            notification();
        }),
    notify: () => {
        config.notify = !config.notify;
        notification();
    },
    logging: () => {
        config.logging = !config.logging;
        showLogs();
    },
    clearlog: () => {
        logs = [];
        draw();
        showLogs();
    },
    copylog: async () => {
        try {
            await navigator.clipboard.writeText(logs.join('\n'));
            toast('Ereignisse kopiert');
        } catch {
            toast('Zwischenablage nicht verfügbar');
        }
    },
    about: () =>
        panel(
            'OwlSwitch',
            card(
                copy(
                    'Interaktiver Entwurf',
                    'Basierend auf OpenSCQ30 von Kyle Scheuing und Mitwirkenden. GPL-3.0-or-later.'
                ),
                true
            ) +
                note(
                    'Geräte, Akkus und Verbindungen sind simuliert. Einige Bedienkonzepte sind modellspezifische Entwürfe. Nach dem Neuladen beginnt die Demo von vorn.'
                )
        ),
    reset: () =>
        ask('Demo zurücksetzen?', 'Alle Änderungen dieser Sitzung werden verworfen.', 'Neu starten', () => {
            startTab = 0;
            try {
                localStorage.removeItem(startKey);
            } catch {
                // Storage may be disabled for local files.
            }
            reset();
            draw(true);
        }),
    delay: (i, j, inside) => {
        delayIndex = i;
        guide();
        if (inside) simulation();
    },
    fail: (i, j, inside) => {
        fail = !fail;
        guide();
        if (inside) simulation();
    },
};
for (const key of ['dark', 'auto', 'alt', 'reduce'])
    actions[key] = () => {
        config[key] = !config[key];
        draw();
    };
const keep = new Set([
    'sourceicon',
    'confirm',
    'submit',
    'choice',
    'mode',
    'anc',
    'strength',
    'transparent',
    'wind',
    'tone',
    'ear',
    'cycle',
    'include',
    'update',
    'notify',
    'logging',
    'clearlog',
    'copylog',
    'export',
    'import',
    'delay',
    'fail',
]);
document.addEventListener('click', (e) => {
    const button = e.target.closest('button[data-a]');
    if (!button) {
        if (sheet.open && !sheet.contains(e.target)) dismiss();
        return;
    }
    if (drag || performance.now() < ignoreClick || sheet.classList.contains('closing')) return;
    const [action, i, j] = button.dataset.a.split(':'),
        inside = sheet.contains(button);
    if (
        flight &&
        !['tab', 'delay', 'fail', 'dark', 'reduce', 'close', 'mode', 'eq', 'flat', 'surround'].includes(
            action
        )
    )
        return toast('Wechsel läuft …');
    if (sheet.open && !inside) {
        dismiss();
        return;
    }
    if (action !== 'undo') hideToast();
    if (inside && action !== 'close' && !keep.has(action)) closeSheet();
    actions[action](Number(i), Number(j), inside);
});
document.addEventListener('input', (e) => {
    const el = e.target;
    if (el.dataset.band !== undefined) {
        d.bands[+el.dataset.band] = +el.value;
        d.eq = -1;
        d.active = -1;
        el.previousElementSibling.textContent = el.value;
        $('#chart').innerHTML = graph(d.bands, true);
        $('#eqName').textContent = 'Eigene Kurve · dB';
        $('.grid .on')?.classList.remove('on');
    } else if (el.dataset.value) {
        d[el.dataset.value] = +el.value;
        el.nextElementSibling.textContent = el.value + '%';
    } else if (el.id === 'search') {
        let hits = 0;
        for (const b of sheet.querySelectorAll('.row')) {
            const show = b.textContent.toLowerCase().includes(el.value.trim().toLowerCase());
            b.style.display = show ? '' : 'none';
            if (show) hits++;
        }
        $('#empty').textContent = hits ? '' : 'Kein Demogerät gefunden.';
    }
});
document.addEventListener('keydown', (e) => {
    if (e.key === 'Escape') {
        e.preventDefault();
        if (drag) finishDrag(null);
        else if (sheet.open) dismiss();
        else if (tab) {
            tab = 0;
            draw(true);
        }
    }
    if (e.key === 'Enter' && e.target.id === 'name') {
        e.preventDefault();
        modal();
    }
    if (e.key === 'Tab' && sheet.open) {
        const list = sheet.querySelectorAll('button:not(:disabled),input,textarea');
        if (e.shiftKey && e.target === list[0]) {
            e.preventDefault();
            list[list.length - 1].focus();
        } else if (!e.shiftKey && e.target === list[list.length - 1]) {
            e.preventDefault();
            list[0].focus();
        }
    }
});
// Pointer capture keeps a drag intact across the gaps between targets.
let ignoreClick = 0;
const ghost = $('#ghost');
ghost.innerHTML = I('phones', 24);
phone.addEventListener('pointerdown', (e) => {
    const src = e.target.closest('.peer.live,.art img,.art .box');
    if (!src || sheet.open || !d.connected || !d.multi || flight || drag || e.button !== 0 || !e.isPrimary)
        return;
    drag = { id: e.pointerId, x: e.clientX, y: e.clientY, src, rect: phone.getBoundingClientRect() };
    src.setPointerCapture(e.pointerId);
});
function dropZone(e) {
    const zone = document.elementFromPoint(e.clientX, e.clientY)?.closest('[data-peer]');
    return zone && !zone.matches('.fixed,.live') ? zone : null;
}
phone.addEventListener('pointermove', (e) => {
    if (!drag || drag.id !== e.pointerId) return;
    if (!drag.moved && Math.hypot(e.clientX - drag.x, e.clientY - drag.y) < 6) return;
    drag.moved = true;
    ghost.hidden = false;
    ghost.style.transform = `translate3d(${e.clientX - drag.rect.left - 26}px,${e.clientY - drag.rect.top - 35}px,0)`;
    const over = dropZone(e);
    if (drag.over !== over) {
        drag.over?.classList.remove('over');
        drag.over = over;
        over?.classList.add('over');
    }
});
function finishDrag(e) {
    if (!drag || (e && drag.id !== e.pointerId)) return;
    const { moved, src, id, over } = drag;
    drag = null;
    ghost.hidden = true;
    over?.classList.remove('over');
    if (src.hasPointerCapture(id)) src.releasePointerCapture(id);
    if (!moved) return;
    ignoreClick = performance.now() + 120;
    const zone = e && dropZone(e);
    if (zone) moveTo(+zone.dataset.peer, true);
    else if (e && document.elementFromPoint(e.clientX, e.clientY)?.closest('.fixed'))
        toast('Hauptgerät bleibt fixiert');
}
phone.addEventListener('pointerup', finishDrag);
phone.addEventListener('pointercancel', () => finishDrag(null));
phone.addEventListener('lostpointercapture', () => finishDrag(null));
window.addEventListener('blur', () => finishDrag(null));
reset();
tab = startTab;
draw(true);

// Desktop dragging mirrors a vertical swipe. Keep native touch inertia and range controls.
let scrollDrag;
phone.addEventListener('pointerdown', (e) => {
    const zone = e.target.closest('main,dialog');
    if (
        !zone ||
        drag ||
        e.pointerType !== 'mouse' ||
        e.button !== 0 ||
        e.target.closest('input,textarea,select,.peer,.product,.profiles,.handle')
    )
        return;
    scrollDrag = { id: e.pointerId, zone, start: e.clientY, y: zone.scrollTop };
});
window.addEventListener('pointermove', (e) => {
    if (!scrollDrag || e.pointerId !== scrollDrag.id) return;
    const { zone, id, y, start } = scrollDrag;
    if (Math.abs(e.clientY - start) > 6 && zone.scrollHeight > zone.clientHeight) {
        zone.setPointerCapture(id);
        scrollDrag.active = true;
    }
    if (scrollDrag.active) zone.scrollTop = y + start - e.clientY;
});
for (const event of ['pointerup', 'pointercancel', 'blur'])
    window.addEventListener(event, () => {
        if (scrollDrag?.active) ignoreClick = performance.now() + 90;
        scrollDrag = null;
    });

// Only the grip dismisses a sheet by dragging. Its contents retain native scrolling.
let grab;
sheet.addEventListener('pointerdown', (e) => {
    if (!e.target.matches('.handle') || !e.isPrimary || e.button !== 0) return;
    grab = { id: e.pointerId, start: e.clientY };
    sheet.setPointerCapture(e.pointerId);
});
sheet.addEventListener('pointermove', (e) => {
    if (grab?.id === e.pointerId)
        sheet.style.transform = 'translateY(' + Math.max(0, e.clientY - grab.start) + 'px)';
});
sheet.addEventListener('pointerup', (e) => {
    if (grab?.id !== e.pointerId) return;
    if (e.clientY - grab.start > 46) dismiss();
    else sheet.style.transform = '';
    grab = null;
});
sheet.addEventListener('pointercancel', () => {
    sheet.style.transform = '';
    grab = null;
});
function editSource(i) {
    const options = [...peerIcons, 'speaker', 'music'];
    const labels = ['Handy', 'Laptop', 'Tablet', 'PC', 'TV', 'Lautsprecher', 'Musik'];
    modal = () => {
        const text = $('#name').value.trim();
        if (!text) return $('#name').focus();
        d.peers[i] = text;
        d.icons[i] =
            options[
                Number(
                    sheet
                        .querySelector('[data-a^="sourceicon:"][aria-pressed="true"]')
                        .dataset.a.split(':')[1]
                )
            ];
        closeSheet();
        draw();
        connections();
    };
    panel(
        d.peers[i] ? 'Audioquelle bearbeiten' : 'Audioquelle hinzufügen',
        `<input id="name" aria-label="Gerätename" value="${esc(d.peers[i] || initialPeers[i])}" maxlength="26">` +
            label('Symbol') +
            `<div class="symbols">${options.map((k, n) => B('sourceicon:' + n, I(k, 24) + labels[n], '', `aria-pressed="${d.icons[i] === k}"`)).join('')}</div>` +
            B('submit', 'Speichern', 'primary space')
    );
}
