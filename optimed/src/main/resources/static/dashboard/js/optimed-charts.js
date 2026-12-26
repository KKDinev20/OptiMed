/* Admin dashboard charts, coloured from the CSS tokens. */
(function () {
    var css = getComputedStyle(document.documentElement);
    function token(name) { return css.getPropertyValue(name).trim(); }
    Chart.defaults.font.family = css.getPropertyValue('--bs-body-font-family');
    Chart.defaults.font.size = 13;
    Chart.defaults.color = token('--om-muted');

    function draw(id, type, data, style) {
        var canvas = document.getElementById(id);
        if (!canvas) return;
        new Chart(canvas, {
            type: type,
            data: {
                labels: Object.keys(data).map(function (k) {
                    return /^[A-Z_]+$/.test(k) ? k.charAt(0) + k.slice(1).toLowerCase().replace(/_/g, ' ') : k;
                }),
                datasets: [Object.assign({label: 'Appointments', data: Object.values(data)}, style)]
            },
            options: {
                responsive: true, maintainAspectRatio: false,
                plugins: {legend: {display: false}},
                scales: {
                    x: {grid: {display: false}, border: {color: token('--om-line')}},
                    y: {beginAtZero: true, ticks: {precision: 0, maxTicksLimit: 5}, grid: {color: token('--om-line')}, border: {display: false}}
                }
            }
        });
    }

    fetch('/admin/stats').then(function (r) { if (!r.ok) throw new Error(r.status); return r.json(); }).then(function (s) {
        var line = {borderColor: token('--om-blue'), backgroundColor: token('--om-blue'), borderWidth: 2, pointRadius: 3, tension: 0};
        draw('appointment-bars', 'bar', s.appointmentsByStatus || {}, {backgroundColor: token('--om-blue'), borderRadius: 4, maxBarThickness: 44});
        draw('chart-booked-line', 'line', s.bookedAppointments || {}, line);
        draw('chart-line-tasks', 'line', s.confirmedAppointments || {}, line);
    }).catch(function () {
        document.querySelectorAll('.om-chart').forEach(function (c) {
            c.innerHTML = '<div class="om-empty">This chart could not be loaded. Reload the page to try again.</div>';
        });
    });
})();
