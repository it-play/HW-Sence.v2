'use strict';

const $ = selector => document.querySelector(selector);
const titles = {overview: 'CPU', memory: '메모리', disk: '디스크', network: '네트워크',
    compare: '지표 비교', processes: '프로세스', hardware: '하드웨어'};
const clock = new Intl.DateTimeFormat('ko-KR', {hour: '2-digit', minute: '2-digit', second: '2-digit', hourCycle: 'h23'});
let sort = 'memory';
let timer;
let pending;
let offline = false;

function setTheme(dark) {
    document.documentElement.classList.toggle('dark', dark);
    $('#theme').setAttribute('aria-pressed', dark);
    charts.draw();
}

function updateNavigation() {
    const page = document.body.dataset.page;
    if ($('#title')) $('#title').textContent = titles[page];
    document.title = titles[page] + ' · HW-Sence';
    document.querySelectorAll('nav a').forEach(link => {
        const performance = link.closest('header') && ['memory', 'disk', 'network'].includes(page);
        if (link.hash === '#' + (performance ? 'overview' : page)) link.setAttribute('aria-current', 'page');
        else link.removeAttribute('aria-current');
    });
}

function navigate() {
    const key = location.hash.slice(1);
    const cpuTasks = key === 'processes-cpu';
    document.body.dataset.page = cpuTasks ? 'processes' : Object.hasOwn(titles, key) ? key : 'overview';
    if (cpuTasks) sort = 'cpu';
    else if (key === 'processes') sort = 'memory';
    window.scrollTo(0, 0);
    render(true);
}

function sortProcesses() {
    const table = $('#tasks tbody');
    if (!table) return;
    const rows = [...table.rows].sort((a, b) => Number(b.dataset[sort]) - Number(a.dataset[sort]));
    table.append(...rows);
    const tasks = table.closest('table');
    tasks.dataset.ranking = sort;
    tasks.querySelectorAll('th[data-metric]').forEach(header => {
        if (header.dataset.metric === sort) header.setAttribute('aria-sort', 'descending');
        else header.removeAttribute('aria-sort');
    });
    document.querySelectorAll('[data-sort]').forEach(button => {
        button.setAttribute('aria-pressed', button.dataset.sort === sort);
    });
}

function showState() {
    const report = $('#report');
    const paused = $('#interval').value === '0';
    const warn = offline || Boolean(report.dataset.warning);
    const state = $('#state');
    state.classList.toggle('warn', warn);
    state.classList.toggle('stopped', paused && !warn);
    state.textContent = offline ? '연결 끊김' : warn ? '수집 확인 필요' : paused ? '일시 정지' : '실시간';
    const when = Number(report.dataset.time);
    $('#updated').textContent = when ? clock.format(when) : '';
    $('#updated').title = when ? new Date(when).toLocaleString('ko-KR') : '';
    $('#connection-error').hidden = !offline;
    $('#connection-error').textContent = offline ? '서버에 연결하지 못했습니다. 이전 측정값을 표시합니다.' : '';
}

function render(reset = false) {
    updateNavigation();
    showState();
    sortProcesses();
    if (reset) charts.reset();
    else charts.draw();
}

function schedule() {
    clearTimeout(timer);
    const interval = Number($('#interval').value);
    if (interval && !document.hidden) timer = setTimeout(refresh, interval * 1000);
}

async function refresh(manual = false) {
    if (pending) return;
    pending = new AbortController();
    const timeout = setTimeout(() => pending.abort(), 10000);
    const button = $('#refresh');
    if (manual) button.classList.add('busy');
    try {
        const response = await fetch('live', {cache: 'no-store', signal: pending.signal});
        if (response.status === 401) {
            location.replace(document.baseURI);
            return;
        }
        if (!response.ok) throw new Error('HTTP ' + response.status);
        const template = document.createElement('template');
        template.innerHTML = await response.text();
        const next = template.content.querySelector('#report');
        if (!next) throw new Error('Missing report');
        const old = $('#report');
        const focus = old.contains(document.activeElement) ? document.activeElement : null;
        const scrollers = [...old.querySelectorAll('.core-grid, .table-wrap')];
        old.replaceWith(next);
        next.querySelectorAll('.core-grid, .table-wrap').forEach((elem, i) => {
            elem.scrollLeft = scrollers[i]?.scrollLeft || 0;
            elem.scrollTop = scrollers[i]?.scrollTop || 0;
        });
        offline = false;
        render();
        if (focus?.id) document.getElementById(focus.id)?.focus({preventScroll: true});
        else if (focus?.hash) next.querySelector('a[href="' + focus.hash + '"]')?.focus({preventScroll: true});
    } catch {
        if (!pending.signal.aborted || $('#interval').value !== '0' || manual) offline = true;
        showState();
    } finally {
        clearTimeout(timeout);
        pending = null;
        schedule();
    }
}

document.addEventListener('click', event => {
    const link = event.target.closest('a[href^="#"]');
    if (link && !event.ctrlKey && !event.metaKey && !event.shiftKey) {
        event.preventDefault();
        location.hash = link.hash;
    }
    const button = event.target.closest('button');
    if (!button) return;
    if (button.dataset.range) charts.setRange(button.dataset.range);
    if (button.dataset.sort) {
        sort = button.dataset.sort;
        history.replaceState(null, '', location.pathname + location.search + (sort === 'cpu' ? '#processes-cpu' : '#processes'));
        sortProcesses();
    }
});
$('#refresh').onclick = () => refresh(true);
$('#refresh').onanimationend = event => event.currentTarget.classList.remove('busy');
$('#interval').onchange = () => {
    if ($('#interval').value === '0') pending?.abort();
    else refresh();
    showState();
    schedule();
};
$('#theme').onclick = () => {
    const dark = !document.documentElement.classList.contains('dark');
    setTheme(dark);
    try { localStorage.setItem('hw-sence-theme', dark ? 'dark' : 'light'); } catch {}
};
window.addEventListener('hashchange', navigate);
window.addEventListener('pageshow', event => {
    if (event.persisted && $('#logout')) location.reload();
});
window.addEventListener('resize', charts.draw);
document.addEventListener('visibilitychange', () => {
    if (!document.hidden && $('#interval').value !== '0') refresh();
    else schedule();
});
const systemDark = matchMedia('(prefers-color-scheme: dark)');
function applyTheme() {
    let theme;
    try { theme = localStorage.getItem('hw-sence-theme'); } catch {}
    setTheme(theme ? theme === 'dark' : systemDark.matches);
}
systemDark.addEventListener('change', applyTheme);
applyTheme();
navigate();
document.fonts.ready.then(charts.draw);
schedule();
