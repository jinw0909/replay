window.ProfileVideoUI = (() => {

    const categories = Object.freeze([
        'MATCH_PLAY',
        'RALLY',
        'FOREHAND',
        'BACKHAND',
        'SERVE',
        'RETURN',
        'NET_PLAY',
        'FREE_VIDEO',
        'INTRODUCTION'
    ]);

    const MAX_VIDEOS_PER_CATEGORY = 5;

    function categoryLabel(category) {
        return window.profileVideoCategoryLabels?.[category]
            || category;
    }

    function categoryFromUrl() {
        const value = new URLSearchParams(
            window.location.search
        ).get('profileCategory');

        return categories.includes(value) ? value : null;
    }

    function categoryUrl(path, category) {
        const url = new URL(path, window.location.origin);

        url.searchParams.set('profileCategory', category);

        return url.pathname + url.search + url.hash;
    }

    const categoryIconPaths = {
        MATCH_PLAY: [
            'M4 3h16v18H4z',
            'M4 12h16',
            'M7 3v18M17 3v18',
            'M7 7h10M7 17h10',
            'M12 7v10'
        ],
        RALLY: [
            'M3 8h18l-4-4',
            'M21 16H3l4 4'
        ],
        FOREHAND: [
            'M4 20L15 9',
            'M11 7c0-3 3-5 6-5s5 3 5 6-3 6-6 6-5-3-5-7Z',
            'M2 12c0-4 3-7 7-8'
        ],
        BACKHAND: [
            'M20 20L9 9',
            'M13 7c0-3-3-5-6-5S2 5 2 8s3 6 6 6 5-3 5-7Z',
            'M22 12c0-4-3-7-7-8'
        ],
        SERVE: [
            'M7 22l5-11',
            'M9 7c0-4 2-6 5-6s6 3 6 6-2 6-5 6-6-2-6-6Z',
            'M4 3h1v1H4z'
        ],
        RETURN: [
            'M19 4H9a5 5 0 0 0 0 10h11',
            'm15 9 5 5-5 5'
        ],
        NET_PLAY: [
            'M3 5v16M21 5v16',
            'M3 7h18v10H3z',
            'M3 12h18M9 7v10M15 7v10'
        ],
        FREE_VIDEO: [
            'M3 9h18v12H3z',
            'M3 9 2 5l18-3 1 4Z',
            'm8 4 3 4M15 3l3 4',
            'm10 12 5 3-5 3Z'
        ],
        INTRODUCTION: [
            'M9 3a3 3 0 0 1 6 0v8a3 3 0 0 1-6 0Z',
            'M5 10v1a7 7 0 0 0 14 0v-1',
            'M12 18v4M8 22h8'
        ]
    };

    function createCategoryIcon(category) {

        const ns = 'http://www.w3.org/2000/svg';

        const svg = document.createElementNS(ns, 'svg');

        svg.setAttribute('viewBox', '0 0 24 24');
        svg.setAttribute('fill', 'none');
        svg.setAttribute('stroke', 'currentColor');
        svg.setAttribute('stroke-width', '1.6');
        svg.setAttribute('stroke-linecap', 'round');
        svg.setAttribute('stroke-linejoin', 'round');
        svg.setAttribute('aria-hidden', 'true');

        svg.classList.add('profile-video-category-icon');

        for (const value of categoryIconPaths[category] || []) {

            const path = document.createElementNS(ns, 'path');

            path.setAttribute('d', value);

            svg.append(path);
        }

        return svg;
    }

    function createThumbnail(video) {

        const container = document.createElement('div');

        container.className = 'profile-video-thumbnail';

        if (video.thumbnailUrl) {

            const image = document.createElement('img');

            image.alt = '';
            image.loading = 'lazy';
            image.onerror = () => image.remove();
            image.src = video.thumbnailUrl;

            container.append(image);
        }

        if (video.durationMs != null) {

            const seconds = Math.floor(
                video.durationMs / 1000
            );

            const duration = document.createElement('span');

            duration.className = 'profile-video-duration';

            duration.textContent =
                Math.floor(seconds / 60)
                + ':'
                + String(seconds % 60).padStart(2, '0');

            container.append(duration);
        }

        return container;
    }

    function createDate(video) {

        const element = document.createElement('p');

        element.className = 'profile-video-date';

        element.textContent = (
            video.capturedAt
            || video.createdAt
            || video.registeredAt
            || ''
        ).slice(0, 10);

        return element;
    }

    let memoPopoverSequence = 0;

    function createDateWithMemo(video) {

        const row = document.createElement('div');
        row.className = 'profile-video-date-row';

        row.append(createDate(video));

        const value = video.memo?.trim();

        if (!value) return row;

        const label = window.profileVideoMessages?.memo || 'Memo';

        const button = document.createElement('button');

        button.type = 'button';
        button.className = 'profile-video-memo-button';
        button.setAttribute('aria-label', label);
        button.setAttribute('aria-expanded', 'false');
        button.title = label;

        button.innerHTML = `
            <svg viewBox="0 0 24 24"
                 fill="none"
                 stroke="currentColor"
                 stroke-width="1.7"
                 stroke-linecap="round"
                 stroke-linejoin="round"
                 aria-hidden="true">
                <path d="M4 4h16v11l-5 5H4z"/>
                <path d="M15 20v-5h5"/>
                <path d="M8 8h8M8 12h5"/>
            </svg>
        `;

        const popup = document.createElement('div');

        popup.className = 'profile-video-memo-popover';
        popup.setAttribute('popover', 'auto');
        popup.setAttribute('role', 'region');
        popup.setAttribute('aria-label', label);
        popup.textContent = value;

        popup.id = `profile-memo-${++memoPopoverSequence}`;

        button.setAttribute('popovertarget', popup.id);
        button.setAttribute('popovertargetaction', 'toggle');

        popup.addEventListener('toggle', event => {

            const opened = event.newState === 'open';

            button.setAttribute(
                'aria-expanded',
                String(opened)
            );

            if (!opened) return;

            const anchor = button.getBoundingClientRect();
            const size = popup.getBoundingClientRect();

            const left = Math.max(
                8,
                Math.min(
                    anchor.right - size.width,
                    window.innerWidth - size.width - 8
                )
            );

            const top = anchor.bottom + size.height + 12
                <= window.innerHeight
                ? anchor.bottom + 4
                : Math.max(8, anchor.top - size.height - 4);

            popup.style.left = `${left}px`;
            popup.style.top = `${top}px`;
        });

        row.append(button, popup);

        return row;
    }

    function createButton(label, handler) {

        const button = document.createElement('button');

        button.type = 'button';
        button.className = 'profile-secondary-button';
        button.textContent = label;
        button.onclick = handler;

        return button;
    }

    function emptyState(label) {

        const element = document.createElement('div');

        element.className = 'profile-video-empty';
        element.textContent = label;

        return element;
    }

    return {
        categories,
        MAX_VIDEOS_PER_CATEGORY,
        categoryLabel,
        createCategoryIcon,
        categoryFromUrl,
        categoryUrl,
        createThumbnail,
        createDate,
        createDateWithMemo,
        createButton,
        emptyState
    };

})();
