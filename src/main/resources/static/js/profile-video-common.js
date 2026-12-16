window.ProfileVideoUI = (() => {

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
        createThumbnail,
        createDate,
        createButton,
        emptyState
    };

})();
