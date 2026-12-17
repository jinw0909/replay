function formatVideoDuration(durationMs) {

    if (!durationMs) return '--:--';

    const seconds = Math.floor(durationMs / 1000);

    return `${Math.floor(seconds / 60)}:`
        + String(seconds % 60).padStart(2, '0');
}

function createVideoCard(video, text, showOwner = false) {

    const card = document.createElement('div');

    card.className = 'video-card';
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

    if (showOwner && video.ownerNickname) {

        const owner = document.createElement('div');

        owner.className = 'video-card-owner';
        owner.textContent = video.ownerNickname;

        card.append(owner);
    }

    const meta = document.createElement('div');

    meta.className = 'video-meta';
    meta.textContent = formatVideoDateTime(video);

    const metaRow = document.createElement('div');
    metaRow.className = 'video-card-meta-row';

    metaRow.append(meta);

    if (video.ownedByMe) {

        const memo = createVideoMemo(video);

        if (memo) metaRow.append(memo);
    }

    card.append(metaRow);

    const categories = document.createElement('div');
    categories.className = 'video-categories';

    const items = video.categories || [];

    if (items.length === 0) {

        const tag = document.createElement('span');

        tag.className = 'video-category-tag unsorted';
        tag.textContent = text.unsorted;

        categories.append(tag);

    } else {

        for (const category of items) {

            const tag = document.createElement('span');

            tag.className = 'video-category-tag';
            tag.textContent = category.name;
            tag.title = category.name;

            categories.append(tag);
        }

    }

    card.append(categories);

    const openButton = document.createElement('button');

    openButton.type = 'button';
    openButton.className = 'video-card-open';

    openButton.setAttribute(
        'aria-label',
        [
            video.ownerNickname,
            formatVideoDateTime(video),
            ...items.map(category => category.name)
        ].filter(Boolean).join(' · ')
    );

    card.append(openButton);

    return card;
}