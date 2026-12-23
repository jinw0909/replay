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

    function enableCategoryDrag(tags) {

        let drag = null;

        tags.addEventListener('pointerdown', event => {

            if (event.pointerType !== 'mouse'
                || event.button !== 0
                || !event.isPrimary
                || tags.scrollWidth <= tags.clientWidth) return;

            drag = {
                id: event.pointerId,
                x: event.clientX,
                left: tags.scrollLeft
            };

            tags.setPointerCapture(event.pointerId);
            tags.classList.add('is-dragging');

            event.preventDefault();
        });

        tags.addEventListener('pointermove', event => {

            if (!drag || event.pointerId !== drag.id) return;

            tags.scrollLeft = drag.left
                - (event.clientX - drag.x);
        });

        function stop(event) {

            if (!drag || event.pointerId !== drag.id) return;

            drag = null;
            tags.classList.remove('is-dragging');

            if (tags.hasPointerCapture(event.pointerId)) {
                tags.releasePointerCapture(event.pointerId);
            }
        }

        tags.addEventListener('pointerup', stop);
        tags.addEventListener('pointercancel', stop);
        tags.addEventListener('lostpointercapture', stop);
    }

    function appendCategoryTags(container, video) {

        const items = video.categories || [];

        if (!items.length) return;

        const tags = document.createElement('div');

        tags.className = 'profile-video-category-tags';

        for (const category of items) {

            const tag = document.createElement('span');

            tag.className = 'profile-video-category-tag';
            tag.textContent = category.name;
            tag.title = category.name;

            tags.append(tag);
        }

        if (container.classList.contains('profile-picker-category-slot')) {
            enableCategoryDrag(tags);
        }

        container.append(tags);
    }

    function formatDuration(durationMs) {

        if (durationMs == null) return '';

        const seconds = Math.floor(durationMs / 1000);

        return Math.floor(seconds / 60)
            + ':'
            + String(seconds % 60).padStart(2, '0');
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

    function createDateWithMemo(video) {

        const row = document.createElement('div');
        row.className = 'profile-video-date-row';

        row.append(createDate(video));

        const memo = createVideoMemo(video);

        if (memo) row.append(memo);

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


    function createVideoMediaCard(
        video,
        thumbnail = createThumbnail(video)
    ) {

        const card = document.createElement('div');

        card.className =
            'profile-video-card profile-video-media-card';

        const tags = document.createElement('div');

        tags.className = 'profile-picker-category-slot';

        appendCategoryTags(tags, video);

        card.append(
            createDateWithMemo(video),
            thumbnail,
            tags
        );

        return card;
    }

    function createPickerCard(video, options) {

        const thumbnail = createThumbnail(video);

        const choice = document.createElement('button');

        choice.type = 'button';
        choice.className = 'video-picker-choice';
        choice.dataset.videoId = String(video.id);

        choice.setAttribute(
            'aria-label',
            options.label + ' ' + (
                video.capturedAt || video.createdAt || ''
            ).slice(0, 10)
        );

        choice.setAttribute('aria-pressed', 'false');

        const check = document.createElement('span');

        check.className = 'video-picker-check';
        check.textContent = '✓';
        check.setAttribute('aria-hidden', 'true');

        const status = document.createElement('span');
        status.className = 'video-picker-status';
        status.hidden = true;

        choice.append(check, status);

        choice.onclick = options.onSelect;

        thumbnail.append(choice);

        if (options.preview) {

            const preview = options.preview;

            preview.className = 'video-picker-preview';
            preview.textContent = '▶';

            thumbnail.append(preview);
        }

        const card = createVideoMediaCard(video, thumbnail);

        card.classList.add('video-picker-card');

        return card;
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
        createPickerCard,
        createVideoMediaCard,
        createDate,
        createDateWithMemo,
        appendCategoryTags,
        formatDuration,
        createButton,
        emptyState
    };

})();
