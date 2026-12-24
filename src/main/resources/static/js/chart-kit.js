'use strict';

// The paint contract for all canvas components. CSS resolves light/dark and role aliases.
const chartKit = (() => {
    function theme() {
        const style = getComputedStyle(document.documentElement);
        const token = name => style.getPropertyValue(name).trim();
        return {
            secondary: token('--chart-secondary'), grid: token('--chart-grid'),
            dash: token('--chart-dash').split(/\s+/).map(Number),
            cursor: token('--chart-cursor'), axis: token('--chart-axis'),
            font: token('--chart-font'), point: parseFloat(token('--chart-point')),
            line: Number(token('--chart-line-width')), miniLine: Number(token('--chart-mini-line-width')),
            fill: Number(token('--chart-fill')), miniFill: Number(token('--chart-mini-fill')),
            pairFill: Number(token('--chart-pair-fill'))
        };
    }

    function surface(canvas, theme) {
        const width = canvas.clientWidth, height = canvas.clientHeight;
        const scale = window.devicePixelRatio || 1;
        canvas.width = Math.round(width * scale);
        canvas.height = Math.round(height * scale);
        const ctx = canvas.getContext('2d');
        ctx.scale(scale, scale);
        ctx.font = theme.font;
        ctx.fillStyle = theme.axis;
        ctx.textAlign = 'center';
        const ink = getComputedStyle(canvas).getPropertyValue('--metric-color').trim();
        return {ctx, width, height, ink};
    }

    // Close each measured run separately so a missing sample does not turn into a zero.
    function area(ctx, values, x, y, baseline, ink, line, opacity, dash = []) {
        ctx.strokeStyle = ctx.fillStyle = ink;
        ctx.lineWidth = line;
        ctx.setLineDash(dash);
        let origin;
        values.forEach((value, i) => {
            if (!Number.isFinite(value)) return;
            const px = x(i), py = y(value);
            if (origin === undefined) {
                origin = px;
                ctx.beginPath();
                ctx.moveTo(px, py);
            } else ctx.lineTo(px, py);
            if (!Number.isFinite(values[i + 1])) {
                ctx.stroke();
                ctx.lineTo(px, baseline);
                ctx.lineTo(origin, baseline);
                ctx.closePath();
                ctx.globalAlpha = opacity;
                ctx.fill();
                ctx.globalAlpha = 1;
                origin = undefined;
            }
        });
        ctx.setLineDash([]);
    }

    function preview(canvas, points, total, start, end, theme) {
        if (!canvas.clientWidth) return;
        const {ctx, width, height, ink} = surface(canvas, theme);
        const {core, fields, scale} = canvas.dataset;
        const keys = fields?.split(' ');
        const values = points.map(point => {
            if (core != null) return point.cores[core];
            const parts = keys.map(k => point[k]).filter(Number.isFinite);
            return parts.length ? parts.reduce((a, b) => a + b) : null;
        });
        const percent = core != null || scale === 'percent';
        const ceiling = percent ? 100 : scale === 'bytes' ? total : Math.max(1024, ...values.filter(Number.isFinite));
        if (!ceiling) return;
        area(ctx, values, i => (points[i].time - start) / (end - start) * width,
            value => height - 1 - value / ceiling * (height - 2), height,
            ink, theme.miniLine, theme.miniFill);
    }

    return {theme, surface, area, preview};
})();
