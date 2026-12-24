'use strict';

// Each visible history section has a single time scale and a shared inspection cursor.
const charts = (() => {
    const clock = new Intl.DateTimeFormat('ko-KR', {hour: '2-digit', minute: '2-digit', second: '2-digit', hourCycle: 'h23'});
    let range = 60;
    let cursor = null;
    let inspect;

    function bytes(value, perSecond = false) {
        if (value == null) return '—';
        let unit = 0;
        while (value >= 1024 && unit < 5) {
            value /= 1024;
            unit++;
        }
        return value.toFixed(unit ? 1 : 0) + ' ' + ['B', 'KiB', 'MiB', 'GiB', 'TiB', 'PiB'][unit] + (perSecond ? '/s' : '');
    }

    const percent = value => value == null ? '—' : value.toFixed(1) + '%';

    function plot(canvas, points, total, start, end, theme) {
        const {ctx, width, height, ink} = chartKit.surface(canvas, theme);
        const type = canvas.dataset.scale;
        const keys = canvas.dataset.fields.split(' ');
        const lines = keys.map(key => points.map(p => p[key]));
        const values = lines.flat().filter(Number.isFinite);
        const maximum = Math.max(0, ...values);
        if (type === 'percent') {
            document.getElementById('average').textContent = values.length ? percent(values.reduce((a, b) => a + b) / values.length) : '—';
            document.getElementById('peak').textContent = values.length ? percent(maximum) : '—';
        }
        if (points.length < 2 || !values.length) {
            ctx.fillText(points.length < 2 ? '다음 측정을 기다리는 중입니다' : '측정값이 없습니다', width / 2, height / 2);
            canvas.removeAttribute('data-ready');
            return () => {};
        }
        const ceiling = type === 'percent' ? Math.max(20, Math.ceil(maximum / 20) * 20) :
            type === 'bytes' ? Math.max(total, maximum, 1) : 2 ** Math.ceil(Math.log2(Math.max(1024, maximum)));
        const label = value => type === 'percent' ? value + '%' : bytes(value, type === 'rate');
        // Keep the time axes aligned in comparison mode, even for long transfer rate units.
        const compare = document.body.dataset.page === 'compare';
        const axisWidth = ctx.measureText(compare || type === 'rate' ? '1024.0 MiB/s' : label(ceiling)).width;
        const timeWidth = ctx.measureText('00:00:00').width;
        const lineHeight = Math.ceil(ctx.measureText('0').actualBoundingBoxAscent * 1.6);
        const right = Math.floor(width - axisWidth - lineHeight) + .5;
        const top = Math.ceil(lineHeight / 2) + .5, bottom = height - lineHeight * 1.5 - .5;
        const x = time => .5 + (time - start) / (end - start) * (right - .5);
        const y = value => bottom - value / ceiling * (bottom - top);
        const ticks = [8, 6, 4, 3, 2].find(n => right / n >= timeWidth * 1.7) || 1;
        canvas.dataset.ready = 'true';
        canvas.onpointermove = canvas.onpointerdown = event => {
            const frac = (event.clientX - canvas.getBoundingClientRect().left) / right;
            inspect(start + Math.min(1, Math.max(0, frac)) * (end - start));
        };
        canvas.onpointerleave = () => inspect(null);
        canvas.onblur = () => inspect(null);
        canvas.onkeydown = event => {
            if (event.key === 'Escape') return inspect(null);
            if (event.key !== 'ArrowLeft' && event.key !== 'ArrowRight') return;
            event.preventDefault();
            const at = cursor == null ? points.length - 1 : points.findIndex(p => p.time >= cursor);
            const index = Math.min(points.length - 1, Math.max(0, at + (event.key === 'ArrowLeft' ? -1 : 1)));
            inspect(points[index].time);
        };

        return active => {
            ctx.clearRect(0, 0, width, height);
            ctx.fillStyle = theme.axis;
            ctx.strokeStyle = theme.grid;
            ctx.lineWidth = 1;
            ctx.beginPath();
            for (let i = 0; i <= 4; i++) {
                const value = ceiling * i / 4;
                const py = Math.floor(y(value)) + .5;
                ctx.moveTo(.5, py);
                ctx.lineTo(right, py);
                ctx.textAlign = 'right';
                if (i % 2 === 0 || bottom - top >= lineHeight * 8) ctx.fillText(label(value), width, py + lineHeight / 3);
            }
            for (let i = 0; i <= ticks; i++) {
                const time = start + i * (end - start) / ticks;
                const px = Math.floor(x(time)) + .5;
                ctx.moveTo(px, top);
                ctx.lineTo(px, bottom);
                ctx.textAlign = i === 0 ? 'left' : i === ticks ? 'right' : 'center';
                ctx.fillText(clock.format(time), px, height - 4);
            }
            ctx.stroke();
            if (active) {
                ctx.fillStyle = theme.cursor;
                ctx.fillRect(Math.floor(x(active.time)), top, 1, bottom - top);
            }
            keys.forEach((key, i) => {
                chartKit.area(ctx, lines[i], index => x(points[index].time), y, bottom,
                    i ? theme.secondary : ink, theme.line, keys.length === 1 ? theme.fill : theme.pairFill,
                    i ? theme.dash : []);
                const sample = active || points.at(-1);
                if (sample[key] != null) {
                    const side = active ? theme.point : theme.point * .75;
                    ctx.fillRect(x(sample.time) - side / 2, y(sample[key]) - side / 2, side, side);
                }
            });
        };
    }

    function draw() {
        const host = document.querySelector('.history');
        if (!host) return;
        document.querySelectorAll('[data-range]').forEach(btn => {
            btn.setAttribute('aria-pressed', Number(btn.dataset.range) === range);
        });
        const series = JSON.parse(document.getElementById('report').dataset.series);
        const end = series.at(-1)?.time || Date.now();
        const points = series.filter(p => p.time >= end - range * 1000);
        const start = Math.min(points[0]?.time || end, end - 8000);
        const total = Number(host.dataset.memoryTotal);
        const theme = chartKit.theme();
        document.querySelectorAll('canvas[data-preview], canvas[data-core]').forEach(canvas =>
            chartKit.preview(canvas, points, total, start, end, theme));
        const plots = [...host.querySelectorAll('canvas')].filter(canvas => canvas.clientWidth)
            .map(canvas => plot(canvas, points, total, start, end, theme));
        const readings = host.querySelectorAll('[data-value]');
        inspect = time => {
            const active = time == null || !points.length ? null : points.reduce((a, b) =>
                Math.abs(a.time - time) < Math.abs(b.time - time) ? a : b);
            cursor = active?.time ?? null;
            plots.forEach(paint => paint(active));
            document.querySelector('.cursor-time').textContent = active ? clock.format(active.time) : '';
            const p = active || points.at(-1);
            if (!p) return;
            readings.forEach(node => {
                const key = node.dataset.value;
                if (key === 'memoryPercent') node.textContent = total ? percent(p.memory * 100 / total) : '—';
                else if (key === 'cpu') node.textContent = percent(p.cpu);
                else node.textContent = bytes(p[key], key !== 'memory');
            });
        };
        inspect(cursor);
    }

    return {
        draw,
        reset() { cursor = null; draw(); },
        setRange(value) { range = Number(value); this.reset(); }
    };
})();
