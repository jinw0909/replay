function formatVideoDateTime(video) {

    const value = video.capturedAt || video.createdAt;

    if (!value) return '—';

    const [date, time] = value.split('T');

    return date.replaceAll('-', '.')
        + (time ? ` ${time.slice(0, 5)}` : '');
}

function getVideoConfirmationLabel(video) {

    return video.title?.trim()
        || formatVideoDateTime(video);
}