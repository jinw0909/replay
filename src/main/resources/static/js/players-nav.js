(() => {

    const badge = document.getElementById('players-nav-badge');

    if (!badge) return;

    let revision = 0;

    function render(count) {

        const value = Number(count);

        badge.hidden = !Number.isInteger(value) || value <= 0;
        badge.textContent = value > 99 ? '99+' : String(value);
    }

    async function getCount(url) {

        const response = await fetch(url, {
            credentials: 'same-origin',
            cache: 'no-store'
        });

        if (!response.ok) {
            throw new Error('Request count lookup failed');
        }

        const data = await response.json();

        return Number(data.count) || 0;
    }

    async function refresh() {

        const current = ++revision;

        try {

            const counts = await Promise.all([
                getCount('/api/me/connections/requests/pending-count'),
                getCount('/api/me/coaching/requests/pending-count')
            ]);

            if (current !== revision) return;

            render(counts[0] + counts[1]);

        } catch (error) {

            console.warn('Players badge refresh failed', error);
        }
    }

    document.addEventListener('players:request-count', event => {

        revision++;
        render(event.detail.count);
    });

    document.addEventListener('visibilitychange', () => {

        if (!document.hidden) {
            refresh();
        }
    });

    refresh();

})();
