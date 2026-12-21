window.ProfileBasicEditor = (() => {

    function initialize(profile, renderImage) {

        const byId = id => document.getElementById(id);
        const text = window.portfolioMessages;

        const edit = byId('portfolio-basic-edit');

        if (!edit) return;

        const form = byId('portfolio-basic-form');
        const input = byId('portfolio-nickname-input');
        const save = byId('portfolio-basic-save');
        const cancel = byId('portfolio-basic-cancel');
        const message = byId('portfolio-basic-message');

        const nicknameRow = byId('portfolio-nickname-row');

        const imageEdit = byId('portfolio-image-edit');
        const imageMenu = byId('portfolio-image-menu');

        const imageInput = byId('portfolio-image-input');
        const imageChange = byId('portfolio-image-change');
        const imageDelete = byId('portfolio-image-delete');
        const imageMessage = byId('portfolio-image-message');

        let currentNickname = profile.nickname || '';
        let saving = false;
        let imageBusy = false;

        function updateUI() {

            const busy = saving || imageBusy;

            save.disabled = busy
                || !input.value.trim()
                || input.value.trim() === currentNickname.trim();

            edit.disabled = imageBusy;
            imageEdit.disabled = busy;

            cancel.disabled = busy;
            input.disabled = busy;
            imageChange.disabled = busy;
            imageDelete.disabled = busy;
        }

        function applyImage(url) {

            renderImage(url);

            imageChange.textContent = url
                ? text.imageChange
                : text.imageAdd;

            imageDelete.hidden = !url;
        }

        function closeImageMenu(restoreFocus = false) {

            imageMenu.hidden = true;
            imageEdit.setAttribute('aria-expanded', 'false');

            if (restoreFocus) {
                imageEdit.focus({ preventScroll: true });
            }
        }

        function closeEditor() {

            form.hidden = true;
            nicknameRow.hidden = false;

            input.value = currentNickname;
            message.hidden = true;
        }

        edit.onclick = () => {

            if (saving || imageBusy) return;

            closeImageMenu();

            input.value = currentNickname;

            nicknameRow.hidden = true;
            form.hidden = false;

            message.hidden = true;

            updateUI();
            input.focus({ preventScroll: true });
        };

        cancel.onclick = () => {

            if (saving || imageBusy) return;

            closeEditor();
            edit.focus({ preventScroll: true });
        };

        imageEdit.onclick = () => {

            if (saving || imageBusy) return;

            if (!imageMenu.hidden) {

                closeImageMenu();
                return;
            }

            imageMenu.hidden = false;

            imageEdit.setAttribute(
                'aria-expanded',
                'true'
            );
        };

        document.addEventListener('click', event => {

            if (!imageMenu.hidden
                && !imageMenu.contains(event.target)
                && !imageEdit.contains(event.target)) {

                closeImageMenu();
            }
        });

        document.addEventListener('keydown', event => {

            if (event.key !== 'Escape') return;

            if (!imageMenu.hidden) {

                closeImageMenu(true);

            } else if (!form.hidden && !saving && !imageBusy) {

                closeEditor();
                edit.focus({ preventScroll: true });
            }
        });

        input.addEventListener('input', updateUI);

        form.onsubmit = async event => {

            event.preventDefault();

            if (save.disabled) return;

            saving = true;
            message.hidden = true;

            updateUI();

            try {

                const result = await api(
                    '/api/me/profile/basic',
                    {
                        method: 'PUT',
                        body: JSON.stringify({
                            nickname: input.value.trim()
                        })
                    }
                );

                currentNickname = result.nickname;

                byId('portfolio-nickname').textContent =
                    currentNickname;

                closeEditor();

            } catch (error) {

                message.textContent = error.message;
                message.hidden = false;

            } finally {

                saving = false;

                updateUI();

                if (form.hidden) {
                    edit.focus({ preventScroll: true });
                }
            }
        };

        async function changeImage(method, file = null) {

            if (saving || imageBusy) return;

            imageBusy = true;

            updateUI();

            imageMessage.classList.remove('error');
            imageMessage.textContent = method === 'POST'
                ? text.imageUploading
                : text.imageDeleting;

            try {

                const options = { method };

                if (file) {

                    const blob = await window.ProfileImageEditor
                        .resize(file, text);

                    const data = new FormData();

                    data.append('file', blob, 'profile.jpg');

                    options.body = data;
                }

                const result = await api(
                    '/api/me/profile/image',
                    options
                );

                applyImage(result.profileImageUrl);

                imageMessage.textContent = method === 'POST'
                    ? text.imageSaved
                    : text.imageDeleted;

            } catch (error) {

                imageMessage.textContent =
                    error.message || text.imageProcessError;

                imageMessage.classList.add('error');

            } finally {

                imageBusy = false;

                updateUI();
            }
        }

        imageChange.onclick = () => {

            if (!saving && !imageBusy) {

                closeImageMenu(true);
                imageInput.click();
            }
        };

        imageInput.onchange = async () => {

            const file = imageInput.files[0];

            imageInput.value = '';

            if (file) {
                await changeImage('POST', file);
            }
        };

        imageDelete.onclick = async () => {

            if (saving || imageBusy) return;

            closeImageMenu(true);

            if (window.confirm(text.imageDeleteConfirm)) {
                await changeImage('DELETE');
            }
        };

        window.addEventListener('beforeunload', event => {

            if (saving || imageBusy || (
                !form.hidden
                && input.value.trim() !== currentNickname.trim()
            )) {
                event.preventDefault();
                event.returnValue = '';
            }
        });

        imageChange.textContent = profile.profileImageUrl
            ? text.imageChange
            : text.imageAdd;

        imageDelete.hidden = !profile.profileImageUrl;

        updateUI();
    }

    return { initialize };

})();
