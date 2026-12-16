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
                weekday: 'short'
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
            button.textContent = String(day);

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

    function changeMonth(amount) {

        month = new Date(
            month.getFullYear(),
            month.getMonth() + amount,
            1
        );

        selectedDate = dateKey(month);

        refresh();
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

    function initialize(options) {

        onDateChange = options.onDateChange;
        getFilters = options.getFilters;

        document.getElementById('calendar-prev').onclick =
            () => changeMonth(-1);

        document.getElementById('calendar-next').onclick =
            () => changeMonth(1);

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
