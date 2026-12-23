window.LibraryCalendar = (() => {

    const locale = document.documentElement.lang || 'ko';

    const monthLabel = document.getElementById('calendar-month');
    const weekdays = document.getElementById('calendar-weekdays');
    const days = document.getElementById('calendar-days');
    const message = document.getElementById('calendar-message');
    const selectedLabel =
        document.getElementById('calendar-selected-date');

    const pad = value => String(value).padStart(2, '0');

    function dateKey(date) {
        return `${date.getFullYear()}-`
            + `${pad(date.getMonth() + 1)}-`
            + pad(date.getDate());
    }

    function parseDate(value) {

        if (!/^\d{4}-\d{2}-\d{2}$/.test(value || '')) {
            return null;
        }

        const date = new Date(`${value}T00:00:00`);

        return Number.isNaN(date.getTime())
            || dateKey(date) !== value
            ? null
            : date;
    }

    let selectedDate = dateKey(new Date());
    let month = parseDate(selectedDate);
    month.setDate(1);

    let counts = new Map();
    let requestId = 0;
    let onDateChange = () => {};
    let getFilters = () => new URLSearchParams();

    function renderWeekdays() {

        weekdays.replaceChildren();

        const formatter = new Intl.DateTimeFormat(locale, {
            weekday: 'short'
        });

        for (let i = 0; i < 7; i++) {

            const label = document.createElement('span');
            label.className = 'calendar-weekday';
            label.textContent = formatter.format(
                new Date(2026, 0, 4 + i)
            );

            weekdays.append(label);
        }
    }

    function render() {

        monthLabel.textContent =
            new Intl.DateTimeFormat(locale, {
                year: 'numeric',
                month: 'long'
            }).format(month);

        selectedLabel.textContent =
            new Intl.DateTimeFormat(locale, {
                year: 'numeric',
                month: 'long',
                day: 'numeric',
                weekday: 'long'
            }).format(parseDate(selectedDate));

        days.replaceChildren();

        for (let i = 0; i < month.getDay(); i++) {
            days.append(document.createElement('span'));
        }

        const lastDay = new Date(
            month.getFullYear(),
            month.getMonth() + 1,
            0
        ).getDate();

        const today = dateKey(new Date());

        for (let day = 1; day <= lastDay; day++) {

            const date = new Date(
                month.getFullYear(),
                month.getMonth(),
                day
            );

            const key = dateKey(date);
            const count = counts.get(key) || 0;
            const button = document.createElement('button');

            button.type = 'button';
            button.className = 'calendar-day';
            const number = document.createElement('span');

            number.className = 'calendar-day-number';
            number.textContent = String(day);

            button.append(number);

            button.classList.toggle('today', key === today);
            button.classList.toggle('selected', key === selectedDate);
            button.classList.toggle('has-videos', count > 0);

            button.setAttribute(
                'aria-pressed',
                String(key === selectedDate)
            );

            button.title = `${key} (${count})`;

            button.onclick = () => {
                selectedDate = key;
                render();
                onDateChange(selectedDate);
            };

            days.append(button);
        }
    }

    async function refresh() {

        const id = ++requestId;

        counts = new Map();
        message.textContent = '';
        render();

        const params = new URLSearchParams(getFilters());

        params.set(
            'month',
            dateKey(month).slice(0, 7)
        );

        try {

            const result = await api(
                `/api/videos/calendar?${params}`
            );

            if (id !== requestId) return;

            counts = new Map(
                result.days.map(day => [
                    day.date,
                    day.count
                ])
            );

            render();

        } catch (error) {

            if (id === requestId) {
                message.textContent = error.message;
            }
        }
    }

    let monthAnimation = null;

    function clearMonthAnimation() {

        if (!monthAnimation) return;

        const animation = monthAnimation;

        monthAnimation = null;

        animation.incoming.cancel();
        animation.outgoing.cancel();
        animation.snapshot.remove();
    }

    function prepareMonthAnimation() {

        clearMonthAnimation();

        if (!days.animate
            || window.matchMedia(
                '(prefers-reduced-motion: reduce)'
            ).matches) return null;

        let viewport = days.parentElement;

        if (!viewport.classList.contains('calendar-slide-viewport')) {

            viewport = document.createElement('div');
            viewport.className = 'calendar-slide-viewport';

            days.before(viewport);
            viewport.append(days);
        }

        const snapshot = days.cloneNode(true);

        snapshot.removeAttribute('id');
        snapshot.classList.add('calendar-slide-outgoing');
        snapshot.setAttribute('aria-hidden', 'true');
        snapshot.inert = true;

        return { viewport, snapshot };
    }

    function animateMonthChange(prepared, amount) {

        if (!prepared) return;

        const { viewport, snapshot } = prepared;
        const direction = amount > 0 ? 1 : -1;

        viewport.append(snapshot);

        const timing = {
            duration: 240,
            easing: 'cubic-bezier(0.22, 0.61, 0.36, 1)'
        };

        const incoming = days.animate([
            { transform: `translateX(${direction * 100}%)` },
            { transform: 'translateX(0)' }
        ], timing);

        const outgoing = snapshot.animate([
            { transform: 'translateX(0)' },
            { transform: `translateX(${-direction * 100}%)` }
        ], timing);

        monthAnimation = {
            incoming,
            outgoing,
            snapshot
        };

        outgoing.onfinish = () => {

            if (monthAnimation?.snapshot !== snapshot) return;

            snapshot.remove();
            monthAnimation = null;
        };
    }

    function changeMonth(amount) {

        const prepared = prepareMonthAnimation();

        month = new Date(
            month.getFullYear(),
            month.getMonth() + amount,
            1
        );

        selectedDate = dateKey(month);

        refresh();

        animateMonthChange(prepared, amount);

        onDateChange(selectedDate);
    }

    function setDate(value) {

        const date = parseDate(value);

        if (!date) return false;

        selectedDate = dateKey(date);

        month = new Date(
            date.getFullYear(),
            date.getMonth(),
            1
        );

        return true;
    }

    let monthDragInitialized = false;

    function initializeMonthDrag() {

        if (monthDragInitialized) return;
        monthDragInitialized = true;

        const calendar = days.closest('.library-calendar') || days;

        let gesture = null;
        let suppressClickUntil = 0;

        calendar.addEventListener('pointerdown', event => {

            if (!event.isPrimary || event.button !== 0) return;

            suppressClickUntil = 0;

            if (event.target.closest('.calendar-month-button')) return;

            gesture = {
                id: event.pointerId,
                x: event.clientX,
                y: event.clientY,
                axis: null
            };
        });

        window.addEventListener('pointermove', event => {

            if (!gesture || event.pointerId !== gesture.id) return;

            const dx = event.clientX - gesture.x;
            const dy = event.clientY - gesture.y;

            if (!gesture.axis) {

                if (Math.max(Math.abs(dx), Math.abs(dy)) < 10) return;

                gesture.axis = Math.abs(dx) > Math.abs(dy) * 1.25
                    ? 'horizontal'
                    : 'vertical';
            }

            if (gesture.axis !== 'horizontal') return;

            calendar.classList.add('is-dragging');

            if (event.cancelable) {
                event.preventDefault();
            }
        }, { passive: false });

        window.addEventListener('pointerup', event => {

            if (!gesture || event.pointerId !== gesture.id) return;

            const dx = event.clientX - gesture.x;
            const dy = event.clientY - gesture.y;

            const horizontal = gesture.axis === 'horizontal';
            const moved = gesture.axis !== null;

            gesture = null;

            calendar.classList.remove('is-dragging');

            if (moved) {
                suppressClickUntil = performance.now() + 500;
            }

            if (
                horizontal
                && Math.abs(dx) >= 56
                && Math.abs(dx) > Math.abs(dy) * 1.25
            ) {
                changeMonth(dx < 0 ? 1 : -1);
            }
        });

        window.addEventListener('pointercancel', event => {

            if (gesture?.id !== event.pointerId) return;

            gesture = null;
            calendar.classList.remove('is-dragging');
        });

        calendar.addEventListener('click', event => {

            if (event.detail > 0
                && performance.now() < suppressClickUntil) {

                event.preventDefault();
                event.stopImmediatePropagation();

                suppressClickUntil = 0;
            }
        }, true);
    }

    function initialize(options) {

        onDateChange = options.onDateChange;
        getFilters = options.getFilters;

        document.getElementById('calendar-prev').onclick =
            () => changeMonth(-1);

        document.getElementById('calendar-next').onclick =
            () => changeMonth(1);

        initializeMonthDrag();

        renderWeekdays();
        render();
    }

    return {
        initialize,
        refresh,
        setDate,
        getDate: () => selectedDate
    };

})();
