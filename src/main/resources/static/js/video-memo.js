let memoPopoverSequence = 0;

function createVideoMemo(video) {

    const value = video.memo?.trim();

    if (!value) return null;

    const label = window.videoMemoLabel || 'Memo';

    const button = document.createElement('button');

    button.type = 'button';
    button.className = 'video-memo-button';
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

    popup.className = 'video-memo-popover';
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

    button.addEventListener('click', event => {
        event.stopPropagation();
    });

    popup.addEventListener('click', event => {
        event.stopPropagation();
    });

    const fragment = document.createDocumentFragment();

    fragment.append(button, popup);

    return fragment;
}

