(() => {

    const LESSONS_API = '/api/me/lessons';

    const INVITATIONS_API =
        `${LESSONS_API}/invitations`;

    const messages = window.connectionMessages;

    const $ = id => document.getElementById(id);

    const controls = $('connection-controls');
    const message = $('connection-message');
    const language = $('language-select');

    const codeInput = $('invitation-code');
    const previewPanel = $('invitation-preview');

    const issuedPanel = $('issued-invitation');
    const issuedCode = $('issued-invitation-code');

    const inviteButtons = Array.from(
        document.querySelectorAll('[data-invite-type]')
    );

    let busy = false;
    let hasCoach = false;
    let previewCode = null;

    const dateFormatter = new Intl.DateTimeFormat(
        document.documentElement.lang || 'ko',
        {
            dateStyle: 'medium',
            timeStyle: 'short'
        }
    );

    function formatDate(value) {

        return value
            ? dateFormatter.format(new Date(value))
            : '';
    }

    function showMessage(text = '', type = '') {

        message.textContent = text;

        message.classList.toggle(
            'error',
            type === 'error'
        );

        message.classList.toggle(
            'success',
            type === 'success'
        );
    }

    function syncControls() {

        controls.disabled = busy;

        if (language) {

            language.disabled =
                busy || !issuedPanel.hidden;
        }

        inviteButtons.forEach(button => {

            button.disabled = !issuedPanel.hidden;
        });

        const coachButton = $('invite-coach-button');

        if (coachButton) {
            coachButton.hidden = hasCoach;
        }
    }

    async function run(action) {

        if (busy) {
            return;
        }

        busy = true;

        syncControls();

        try {

            await action();

        } catch (error) {

            showMessage(
                error.message,
                'error'
            );

        } finally {

            busy = false;

            syncControls();
        }
    }

    function createElement(
        tag,
        className = '',
        text = ''
    ) {

        const element = document.createElement(tag);

        if (className) {
            element.className = className;
        }

        element.textContent = text;

        return element;
    }

    function createButton(
        text,
        action
    ) {

        const button = createElement(
            'button',
            'connection-text-button',
            text
        );

        button.type = 'button';

        button.addEventListener(
            'click',
            action
        );

        return button;
    }

    function renderEmpty(container) {

        container.append(
            createElement(
                'p',
                'connection-empty',
                messages.empty
            )
        );
    }

    // 연결 사용자 렌더링

    function renderLessons(
        containerId,
        lessons
    ) {

        const container = $(containerId);

        if (!container) {
            return;
        }

        container.replaceChildren();

        if (!lessons.length) {

            renderEmpty(container);

            return;
        }

        lessons.forEach(lesson => {

            const row = createElement(
                'div',
                'connection-person'
            );

            const nickname =
                lesson.nickname
                || lesson.username;

            const avatar = createElement(
                'div',
                'connection-avatar'
            );

            avatar.setAttribute(
                'aria-hidden',
                'true'
            );

            const initial = createElement(
                'span',
                'connection-avatar-initial',
                Array.from(nickname)[0]?.toUpperCase() || '?'
            );

            avatar.append(initial);

            if (lesson.profileImageUrl) {

                const image = document.createElement('img');

                image.alt = '';
                image.loading = 'eager';
                image.decoding = 'async';
                image.hidden = true;

                image.addEventListener('load', () => {

                    initial.hidden = true;
                    image.hidden = false;

                }, { once: true });

                image.addEventListener('error', () => {

                    image.remove();
                    initial.hidden = false;

                }, { once: true });

                avatar.append(image);

                image.src = lesson.profileImageUrl;
            }

            const identity = createElement(
                'div',
                'roster-connection-identity'
            );

            identity.append(
                createElement(
                    'strong',
                    '',
                    nickname
                ),

                createElement(
                    'span',
                    '',
                    `@${lesson.username}`
                ),

                createElement(
                    'span',
                    '',
                    formatDate(lesson.startedAt)
                            + (lesson.endedAt
                                ? ' ~ ' + formatDate(lesson.endedAt)
                                : '')
                )
            );

            row.append(avatar, identity);

            if (lesson.status === 'ACTIVE') {

                const actionButton = createButton(
                    messages.endLesson,
                    () => endLesson(lesson)
                );

                row.append(actionButton);
            }

            container.append(row);
        });
    }

    // 초대 목록 렌더링

    function renderInvitations(invitations) {

        const container = $('invitation-list');

        container.replaceChildren();

        if (!invitations.length) {

            renderEmpty(container);

            return;
        }

        invitations.forEach(invitation => {

            const row = createElement(
                'div',
                'invitation-item'
            );

            const identity = createElement(
                'div',
                'roster-connection-identity'
            );

            identity.append(

                createElement(
                    'strong',
                    '',
                    messages.types[invitation.type]
                ),

                createElement(
                    'span',
                    '',
                    formatDate(invitation.createdAt)
                )
            );

            if (invitation.status === 'AVAILABLE') {

                identity.append(
                    createElement(
                        'span',
                        '',
                        `${messages.expires}: ${
                            formatDate(invitation.expiresAt)
                        }`
                    )
                );
            }

            if (invitation.usedByUsername) {

                identity.append(
                    createElement(
                        'span',
                        '',
                        `${
                            invitation.usedByNickname
                            || invitation.usedByUsername
                        } (@${invitation.usedByUsername})`
                    )
                );
            }

            const status = createElement(
                'span',
                'invitation-status',
                messages.statuses[invitation.status]
            );

            status.dataset.status = invitation.status;

            row.append(identity, status);

            if (invitation.status === 'AVAILABLE') {

                row.append(
                    createButton(
                        messages.revoke,
                        () => revokeInvitation(invitation)
                    )
                );
            }

            container.append(row);
        });
    }

    // 목록 조회

    async function refresh() {

        const [data, invitations] =
            await Promise.all([
                api(LESSONS_API),
                api(INVITATIONS_API)
            ]);


        const learning = data.learning || [];
        const teaching = data.teaching || [];

        const activeLearning = learning.filter(
            lesson => lesson.status === 'ACTIVE'
        );

        const activeTeaching = teaching.filter(
            lesson => lesson.status === 'ACTIVE'
        );

        hasCoach = activeLearning.length > 0;

        renderLessons(
            'coach-list',
            activeLearning
        );

        renderLessons(
            'student-list',
            activeTeaching
        );

        renderLessons(
            'lesson-history-list',
            [...learning, ...teaching]
                .filter(lesson => lesson.status === 'ENDED')
                .sort((a, b) =>
                    new Date(b.endedAt) - new Date(a.endedAt)
                )
        );


        renderInvitations(invitations);

        syncControls();
    }

    async function refreshAfterChange() {

        try {

            await refresh();

        } catch (error) {

            showMessage(
                `${messages.refreshError} ${error.message}`,
                'error'
            );
        }
    }

    // 초대 코드 발급

    function createInvitation(type) {

        if (!issuedPanel.hidden) {
            return;
        }

        run(async () => {

            showMessage();

            const invitation = await api(
                INVITATIONS_API,
                {
                    method: 'POST',
                    body: JSON.stringify({ type })
                }
            );

            issuedCode.value = invitation.code;

            $('issued-invitation-expiry').textContent =
                `${messages.expires}: ${
                    formatDate(invitation.expiresAt)
                }`;

            issuedPanel.hidden = false;

            syncControls();

            issuedPanel.scrollIntoView({
                behavior: 'smooth',
                block: 'nearest'
            });

            await refreshAfterChange();
        });
    }

    inviteButtons.forEach(button => {

        button.addEventListener('click', () => {

            createInvitation(
                button.dataset.inviteType
            );
        });
    });

    // 초대 코드 복사

    $('copy-invitation-button')
        .addEventListener('click', async () => {

            try {

                await navigator.clipboard.writeText(
                    issuedCode.value
                );

                showMessage(
                    messages.copied,
                    'success'
                );

            } catch (error) {

                issuedCode.focus();
                issuedCode.select();

                showMessage(
                    messages.copyError
                );
            }
        });

    $('close-issued-invitation')
        .addEventListener('click', () => {

            issuedCode.value = '';

            issuedPanel.hidden = true;

            syncControls();

            showMessage();
        });

    // 초대 코드 확인

    function clearPreview() {

        previewCode = null;

        previewPanel.hidden = true;
    }

    codeInput.addEventListener(
        'input',
        clearPreview
    );

    $('invitation-preview-form')
        .addEventListener('submit', event => {

            event.preventDefault();

            run(async () => {

                showMessage();

                clearPreview();

                const code = codeInput.value
                    .trim()
                    .toUpperCase();

                const validCode =
                    /^(?:[A-HJ-NP-Z2-9]{16}|[A-HJ-NP-Z2-9]{4}(?:-[A-HJ-NP-Z2-9]{4}){3})$/;

                if (!validCode.test(code)) {

                    showMessage(
                        messages.invalidCode,
                        'error'
                    );

                    return;
                }

                const invitation = await api(
                    `${INVITATIONS_API}/preview`,
                    {
                        method: 'POST',
                        body: JSON.stringify({ code })
                    }
                );

                $('invitation-inviter-name').textContent =
                    invitation.inviterNickname;

                $('invitation-inviter-username').textContent =
                    `@${invitation.inviterUsername}`;

                $('invitation-description').textContent =
                    messages.descriptions[invitation.type];

                previewCode = code;

                previewPanel.hidden = false;
            });
        });

    // 초대 수락

    $('invitation-accept-button')
        .addEventListener('click', () => {

            if (!previewCode) {
                return;
            }

            run(async () => {

                showMessage();

                await api(
                    `${INVITATIONS_API}/accept`,
                    {
                        method: 'POST',
                        body: JSON.stringify({
                            code: previewCode
                        })
                    }
                );

                clearPreview();

                codeInput.value = '';

                showMessage(
                    messages.accepted,
                    'success'
                );

                await refreshAfterChange();
            });
        });

    $('invitation-cancel-preview')
        .addEventListener('click', () => {

            clearPreview();

            showMessage();
        });

    // 초대 취소

    function revokeInvitation(invitation) {

        if (!window.confirm(messages.revokeConfirm)) {
            return;
        }

        run(async () => {

            showMessage();

            await api(
                `${INVITATIONS_API}/${invitation.invitationId}`,
                {
                    method: 'DELETE'
                }
            );

            showMessage(
                messages.revoked,
                'success'
            );

            await refreshAfterChange();
        });
    }

    // 사용자 연결 해제

    function endLesson(lesson) {

        const name = lesson.nickname
            || lesson.username;

        if (!window.confirm(
            `${name}\n\n${messages.endLessonConfirm}`
        )) {
            return;
        }

        run(async () => {

            showMessage();

            await api(
                `${LESSONS_API}/${lesson.lessonId}/end`,
                {
                    method: 'POST'
                }
            );

            showMessage(
                messages.lessonEnded,
                'success'
            );

            await refreshAfterChange();
        });
    }

    // 최초 진입

    run(async () => {

        showMessage(messages.loading);

        await refresh();

        showMessage();
    });

})();
