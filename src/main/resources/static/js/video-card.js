function formatVideoDuration(durationMs) {

    if (!durationMs) return '--:--';

    const seconds = Math.floor(durationMs / 1000);

    return `${Math.floor(seconds / 60)}:`
        + String(seconds % 60).padStart(2, '0');
}

function createVideoCard(video, text, showOwner = false) {

    const card = document.createElement('button');

    card.className = 'video-card';
    card.type = 'button';
    card.dataset.videoId = String(video.id);

    const preview = document.createElement('div');
    preview.className = 'video-preview';

    const playIcon = document.createElement('span');
    playIcon.className = 'play-icon';
    playIcon.textContent = '▶';

    const duration = document.createElement('span');
    duration.className = 'video-duration';
    duration.textContent = formatVideoDuration(video.durationMs);

    preview.append(playIcon, duration);

    if (!showOwner && video.favorite) {

        const favorite = document.createElement('span');

        favorite.className = 'video-favorite';
        favorite.textContent = '★';

        favorite.setAttribute('aria-label', text.favorite);

        preview.append(favorite);
    }

    if (video.thumbnailUrl) {

        const image = document.createElement('img');

        image.className = 'video-thumbnail';
        image.alt = '';
        image.loading = 'lazy';
        image.decoding = 'async';

        image.onload = () => {
            preview.classList.add('has-thumbnail');
        };

        image.onerror = () => {
            image.remove();
        };

        preview.prepend(image);

        image.src = video.thumbnailUrl;
    }

    card.append(preview);

    if (video.title?.trim()) {

        const description = document.createElement('div');

        description.className = 'video-card-title';
        description.textContent = video.title.trim();
        description.title = description.textContent;

        card.append(description);
    }

    if (showOwner && video.ownerNickname) {

        const owner = document.createElement('div');

        owner.className = 'video-card-owner';
        owner.textContent = video.ownerNickname;

        card.append(owner);
    }

    const meta = document.createElement('div');

    meta.className = 'video-meta';
    meta.textContent = formatVideoDateTime(video);

    card.append(meta);

    const categories = document.createElement('div');
    categories.className = 'video-categories';

    const items = video.categories || [];

    if (items.length === 0) {

        const tag = document.createElement('span');

        tag.className = 'video-category-tag unsorted';
        tag.textContent = text.unsorted;

        categories.append(tag);

    } else {

        for (const category of items.slice(0, 2)) {

            const tag = document.createElement('span');

            tag.className = 'video-category-tag';
            tag.textContent = category.name;
            tag.title = category.name;

            categories.append(tag);
        }

        if (items.length > 2) {

            const more = document.createElement('span');

            more.className = 'video-category-tag more';
            more.textContent = `+${items.length - 2}`;

            more.title = items.slice(2)
                .map(category => category.name)
                .join(' · ');

            categories.append(more);
        }
    }

    card.append(categories);

    return card;
}