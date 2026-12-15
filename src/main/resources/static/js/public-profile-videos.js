(() => {

    const text = window.profileVideoMessages;

    const byId = id => document.getElementById(id);

    const representative = byId('profile-representative-video');
    const list = byId('public-profile-video-list');
    const message = byId('public-profile-videos-message');

    const playerDialog = byId('profile-video-player-dialog');
    const player = byId('profile-video-player');
    const playerMessage = byId('profile-video-player-message');

    const username = document.querySelector(
        '.public-profile-page'
    ).dataset.username;

    const baseUrl =
        '/api/users/profile/'
        + encodeURIComponent(username)
        + '/videos';

    let playbackRequest = 0;

    function emptyState(label) {

        const element = document.createElement('div');

        element.className = 'profile-video-empty';
        element.textContent = label;

        return element;
    }

    function createThumbnail(video) {

        const button = document.createElement('button');

        button.type = 'button';
        button.className = 'profile-video-thumbnail';
        button.setAttribute('aria-label', text.play);

        const icon = document.createElement('span');

        icon.className = 'profile-video-play-icon';
        icon.textContent = '▶';

        button.append(icon);

        if (video.thumbnailUrl) {

            const image = document.createElement('img');

            image.alt = '';
            image.loading = 'lazy';
            image.onerror = () => image.remove();

            image.src = video.thumbnailUrl;

            button.prepend(image);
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

            button.append(duration);
        }

        button.onclick = () => playVideo(video.videoId);

        return button;
    }

    async function playVideo(videoId) {

        if (playerDialog.open) return;

        const request = ++playbackRequest;

        playerMessage.textContent = text.loading;

        player.removeAttribute('src');
        player.load();

        playerDialog.showModal();

        try {

            const result = await api(
                `${baseUrl}/${videoId}/playback`
            );

            if (!playerDialog.open
                || request !== playbackRequest) return;

            player.src = result.url;

            playerMessage.textContent = '';

            player.play().catch(() => {});

        } catch (error) {

            if (request === playbackRequest
                && playerDialog.open) {

                playerMessage.textContent = error.message;
            }
        }
    }

    function createVideoCard(video) {

        const card = document.createElement('div');

        card.className = 'profile-video-card';

        card.append(createThumbnail(video));

        const date = document.createElement('p');

        date.className = 'profile-video-date';

        date.textContent = (
            video.capturedAt || video.registeredAt || ''
        ).slice(0, 10);

        card.append(date);

        return card;
    }

    function renderVideos(videos) {

        representative.replaceChildren();
        list.replaceChildren();

        const mainVideo = videos.find(
            video => video.representative
        );

        representative.append(
            mainVideo
                ? createThumbnail(mainVideo)
                : emptyState(text.noRepresentative)
        );

        if (!videos.length) {

            list.append(emptyState(text.empty));

            return;
        }

        for (const video of videos) {

            list.append(createVideoCard(video));
        }
    }

    window.loadPublicProfileVideos = async () => {

        message.textContent = text.loading;

        try {

            const videos = await api(baseUrl);

            renderVideos(videos);

            message.textContent = '';

        } catch (error) {

            representative.replaceChildren();
            list.replaceChildren();

            message.textContent = error.message;
        }
    };

    byId('profile-video-player-close').onclick = () => {

        playerDialog.close();
    };

    playerDialog.addEventListener('close', () => {

        playbackRequest++;

        player.pause();

        player.removeAttribute('src');

        player.load();

        playerMessage.textContent = '';
    });

    player.addEventListener('error', () => {

        if (playerDialog.open && player.getAttribute('src')) {

            playerMessage.textContent = text.playbackError;
        }
    });

})();
