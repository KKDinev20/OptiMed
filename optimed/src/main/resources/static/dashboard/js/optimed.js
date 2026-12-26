/* Behaviour shared by all OptiMed pages. */
(function () {
    // Mark the sidebar link whose address is the longest match for this page.
    var path = location.pathname.replace(/\/+$/, ''), best = null, bestLen = -1;
    document.querySelectorAll('.om-nav a[href]').forEach(function (a) {
        var href = new URL(a.href).pathname.replace(/\/+$/, '');
        if ((path === href || path.indexOf(href + '/') === 0) && href.length > bestLen) { best = a; bestLen = href.length; }
    });
    // The record page is /doctor/patient/{id} while the menu says /doctor/patients.
    if (!best) best = document.querySelector('.om-nav a[href^="' + path.replace(/\/[^/]*$/, '') + '"]');
    if (best) { best.classList.add('active'); best.setAttribute('aria-current', 'page'); }

    // Keep search filters filled in, and carry them through the page links.
    var form = document.querySelector('form[data-keep-filters]');
    if (form) {
        var params = new URLSearchParams(location.search);
        Array.prototype.forEach.call(form.elements, function (el) {
            if (!el.name || !params.get(el.name)) return;
            el.value = params.get(el.name);
            document.querySelectorAll('.pagination a').forEach(function (a) {
                var url = new URL(a.href);
                url.searchParams.set(el.name, params.get(el.name));
                a.href = url;
            });
        });
    }

    // Show the chosen photo before it is uploaded.
    document.querySelectorAll('[data-photo]').forEach(function (box) {
        box.querySelector('input[type=file]').addEventListener('change', function () {
            if (!this.files[0]) return;
            var avatar = box.querySelector('.om-avatar'), img = avatar.querySelector('img');
            if (!img) { img = document.createElement('img'); img.alt = ''; avatar.appendChild(img); }
            img.src = URL.createObjectURL(this.files[0]);
        });
    });

    // Working hours: rows are renumbered so Spring always binds a gap-free list.
    function renumber(list) {
        list.querySelectorAll('.om-slot-row').forEach(function (row, i) {
            var inputs = row.querySelectorAll('input');
            inputs[0].name = 'availableTimeSlots[' + i + '].startTime';
            inputs[1].name = 'availableTimeSlots[' + i + '].endTime';
        });
    }
    document.addEventListener('click', function (e) {
        var add = e.target.closest('[data-add-slot]'), remove = e.target.closest('[data-remove-slot]');
        if (add) {
            var list = document.querySelector(add.dataset.addSlot), row = document.createElement('div');
            row.className = 'om-slot-row';
            row.innerHTML = '<label class="form-label mb-0">From<input class="form-control mt-1" required type="time"></label>' +
                '<label class="form-label mb-0">To<input class="form-control mt-1" required type="time"></label>' +
                '<button class="btn btn-danger" data-remove-slot type="button">Remove</button>';
            list.appendChild(row); renumber(list); row.querySelector('input').focus();
        }
        if (remove) { var l = remove.closest('.om-slot-row').parentNode; remove.closest('.om-slot-row').remove(); renumber(l); }

        var del = e.target.closest('[data-delete-review]');
        if (del && confirm('Delete this review?')) {
            var headers = {};
            headers[document.querySelector('meta[name="_csrf_header"]').content] = document.querySelector('meta[name="_csrf"]').content;
            fetch('/doctor/reviews/delete/' + del.dataset.deleteReview, {method: 'POST', headers: headers})
                .then(function (r) { if (!r.ok) throw new Error(r.status); location.reload(); })
                .catch(function () { alert('The review could not be deleted. Reload the page and try again.'); });
        }
    });

    document.querySelectorAll('form[data-confirm]').forEach(function (f) {
        f.addEventListener('submit', function (e) { if (!confirm(f.dataset.confirm)) e.preventDefault(); });
    });
})();
