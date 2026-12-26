/* Booking form: specialization -> doctors -> hours. */
(function () {
    var spec = document.getElementById('specialization'), doctor = document.getElementById('doctor'),
        slots = document.getElementById('availableTimeSlots'), time = document.getElementById('appointmentTime'),
        date = document.getElementById('appointmentDate'), dateHint = document.getElementById('dateHint'),
        WEEK = ['SUNDAY', 'MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY'], doctors = {};

    // No booking in the past (local date, not UTC).
    var now = new Date();
    date.min = new Date(now - now.getTimezoneOffset() * 60000).toISOString().slice(0, 10);

    function checkDate() {
        var d = doctors[doctor.value];
        dateHint.textContent = '';
        if (!d || !d.availableDays || !d.availableDays.length || !date.value) return;
        var day = WEEK[new Date(date.value + 'T00:00').getDay()];
        if (d.availableDays.indexOf(day) < 0) {
            dateHint.textContent = d.fullName + ' does not see patients on ' + day.charAt(0) + day.slice(1).toLowerCase() + 's.';
        }
    }

    function placeholder(text) { doctor.replaceChildren(new Option(text, '')); }
    function hint(text, isError) {
        var p = document.createElement('p');
        p.className = isError ? 'om-error mt-0 mb-0' : 'om-hint mt-0';
        p.textContent = text; slots.replaceChildren(p);
    }
    function json(url) {
        return fetch(url).then(function (r) { if (!r.ok) throw new Error(r.status); return r.json(); });
    }

    function loadDoctors(preselect) {
        var wanted = spec.value;
        doctors = {}; checkDate();
        hint('Choose a doctor to see their hours.');
        if (!wanted) { placeholder('Choose a specialization first'); return; }
        placeholder('Loading');
        json('/patient/doctors/' + encodeURIComponent(wanted)).then(function (list) {
            if (spec.value !== wanted) return;
            placeholder(list.length ? 'Choose a doctor' : 'No doctors for this specialization yet');
            list.forEach(function (d) { doctors[d.id] = d; doctor.add(new Option(d.fullName, d.id)); });
            if (preselect && doctors[preselect]) { doctor.value = preselect; loadSlots(); }
        }).catch(function () { placeholder('Doctors could not be loaded. Choose the specialization again.'); });
    }

    function loadSlots() {
        var wanted = doctor.value;
        checkDate();
        if (!wanted) { hint('Choose a doctor to see their hours.'); return; }
        hint('Loading hours');
        json('/patient/doctor/' + encodeURIComponent(wanted) + '/available-time-slots').then(function (list) {
            if (doctor.value !== wanted) return;
            if (!list.length) { hint('This doctor has not added any hours yet.'); return; }
            slots.replaceChildren.apply(slots, list.map(function (s) {
                var b = document.createElement('button');
                b.type = 'button'; b.className = 'om-slot';
                b.setAttribute('aria-pressed', 'false');
                b.dataset.start = String(s.startTime).slice(0, 5);
                b.textContent = b.dataset.start + ' to ' + String(s.endTime).slice(0, 5);
                return b;
            }));
        }).catch(function () { hint('Hours could not be loaded. Choose the doctor again.', true); });
    }

    // Picking a block of hours fills in its start time, which can still be changed.
    slots.addEventListener('click', function (e) {
        var b = e.target.closest('button.om-slot');
        if (!b) return;
        slots.querySelectorAll('button').forEach(function (x) { x.setAttribute('aria-pressed', String(x === b)); });
        time.value = b.dataset.start;
    });
    spec.addEventListener('change', function () { loadDoctors(); });
    doctor.addEventListener('change', loadSlots);
    date.addEventListener('change', checkDate);

    // Arriving from a doctor's profile (?specialization=X&doctorId=Y), or back after a failed submit.
    var params = new URLSearchParams(location.search);
    if (params.get('specialization')) spec.value = params.get('specialization');
    if (spec.value) loadDoctors(params.get('doctorId') || doctor.dataset.selected);
})();
