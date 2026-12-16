window.ProfileVideoPlayer = (() => {

    const text = window.portfolioMessages;
    const ui = window.ProfileVideoUI;

    const byId = id => document.getElementById(id);

    const content = byId('portfolio-video-content');
    const empty = byId('portfolio-video-empty');
    const message = byId('portfolio-videos-message');

    const poster = byId('portfolio-video-poster');

    const posterImage =
        byId('portfolio-video-poster-image');

    const player = byId('portfolio-video-player');

    const list = byId('portfolio-video-list');

    const previous = byId('portfolio-video-prev');
    const next = byId('portfolio-video-next');
    const position = byId('portfolio-video-position');

    const representativeLabel =
        byId('portfolio-representative-label');

    let videos = [];
    let selectedIndex = -1;
    let requestId = 0;

    let ownProfile = false;
    let baseUrl = '';

    function stopPlayback() {

        ++requestId;

        player.pause();

        player.removeAttribute('src');

        player.load();

        player.hidden = true;

        poster.hidden = false;
        poster.disabled = false;
        poster.classList.remove('loading');

        message.textContent = '';
    }

    function updateSelection() {

        const selected = videos[selectedIndex];

        if (!selected) return;

        position.textContent =
            `${selectedIndex + 1} / ${videos.length}`;

        previous.disabled = selectedIndex <= 0;

        next.disabled =
            selectedIndex >= videos.length - 1;

        representativeLabel.hidden =
            !selected.representative;

        list.querySelectorAll('button')
            .forEach((button, index) => {

                const active = index === selectedIndex;

                button.classList.toggle(
                    'selected',
                    active
                );

                button.setAttribute(
                    'aria-pressed',
                    String(active)
                );
            });

        const active =
            list.children[selectedIndex];

        if (active) {

            const itemRect =
                active.getBoundingClientRect();

            const listRect =
                list.getBoundingClientRect();

            if (itemRect.left < listRect.left
                || itemRect.right > listRect.right) {

                list.scrollLeft +=
                    itemRect.left - listRect.left
                    - (list.clientWidth - active.offsetWidth) / 2;
            }
        }
    }

    function selectVideo(index) {

        if (index < 0 || index >= videos.length) return;

        if (selectedIndex === index) return;

        stopPlayback();

        selectedIndex = index;

        const video = videos[index];

        posterImage.hidden = true;
        posterImage.removeAttribute('src');

        if (video.thumbnailUrl) {

            posterImage.src = video.thumbnailUrl;
            posterImage.hidden = false;
        }

        updateSelection();
    }

    function playbackUrl(videoId) {

        if (ownProfile) {

            return `/api/videos/${videoId}/playback`;
        }

        return `${baseUrl}/${videoId}/playback`;
    }

    async function playSelected() {

        const video = videos[selectedIndex];

        if (!video || poster.disabled) return;

        const id = ++requestId;

        poster.disabled = true;
        poster.classList.add('loading');

        message.textContent = '';

        try {

            const result = await api(
                playbackUrl(video.videoId)
            );

            if (id !== requestId) return;

            if (!result.url) {

                throw new Error(text.playbackError);
            }

            poster.classList.remove('loading');

            player.src = result.url;

            poster.hidden = true;
            player.hidden = false;

            message.textContent = '';

            player.play().catch(() => {
                // Mobile autoplay restrictions:
                // native video controls remain available.
            });

        } catch (error) {

            if (id !== requestId) return;

            stopPlayback();

            message.textContent =
                error.message || text.playbackError;
        }
    }

    function renderThumbnails() {

        list.replaceChildren();

        videos.forEach((video, index) => {

            const button = document.createElement('button');

            button.type = 'button';

            button.className =
                'portfolio-video-item';

            button.setAttribute(
                'aria-label',
                `${text.play} ${index + 1}`
            );

            button.setAttribute('aria-pressed', 'false');

            button.append(ui.createThumbnail(video));

            if (video.representative) {

                const indicator =
                    document.createElement('span');

                indicator.className =
                    'portfolio-featured-indicator';

                indicator.textContent = '★';

                indicator.setAttribute(
                    'aria-hidden',
                    'true'
                );

                button.append(indicator);
            }

            button.onclick = () => selectVideo(index);

            list.append(button);
        });
    }

    poster.onclick = playSelected;

    previous.onclick = () => {
        selectVideo(selectedIndex - 1);
    };

    next.onclick = () => {
        selectVideo(selectedIndex + 1);
    };

    posterImage.onerror = () => {
        posterImage.hidden = true;
    };

    player.addEventListener('error', () => {

        if (!player.getAttribute('src')) return;

        stopPlayback();

        message.textContent = text.playbackError;
    });

    window.addEventListener('pagehide', stopPlayback);

    async function initialize(options) {

        ownProfile = options.ownProfile;

        baseUrl = ownProfile
            ? '/api/me/profile/videos'
            : '/api/users/profile/'
                + encodeURIComponent(options.username)
                + '/videos';

        message.textContent = text.loading;

        try {

            videos = await api(baseUrl);

            if (!videos.length) {

                content.hidden = true;
                empty.hidden = false;

                message.textContent = '';

                return;
            }

            empty.hidden = true;

            content.hidden = false;

            renderThumbnails();

            const featuredIndex = videos.findIndex(
                video => video.representative
            );

            selectedIndex = -1;

            selectVideo(
                featuredIndex >= 0
                    ? featuredIndex
                    : 0
            );

        } catch (error) {

            content.hidden = true;
            empty.hidden = true;

            message.textContent = error.message;
        }
    }

    return { initialize };

})();
