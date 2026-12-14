const verifyButton =
    document.getElementById('google-password-verify');

const setupMessage =
    document.getElementById('password-setup-message');

if (verifyButton) {

    verifyButton.addEventListener('click', async () => {

        verifyButton.disabled = true;
        setupMessage.textContent = '';

        try {

            const result = await api(
                verifyButton.dataset.url,
                { method: 'POST' }
            );

            window.location.assign(
                result.authorizationUrl
            );

        } catch (error) {

            setupMessage.textContent = error.message;
            verifyButton.disabled = false;
        }
    });
}

const setupForm =
    document.getElementById('password-setup-form');

if (setupForm) {

    const setupFields =
        document.getElementById('password-setup-fields');

    const setupSubmit =
        document.getElementById('password-setup-submit');

    let saving = false;

    setupForm.addEventListener('submit', async (event) => {

        event.preventDefault();

        if (saving) {
            return;
        }

        const payload = {
            newPassword:
                document.getElementById('setup-new-password').value,
            confirmPassword:
                document.getElementById('setup-confirm-password').value
        };

        saving = true;
        setupFields.disabled = true;
        setupSubmit.disabled = true;
        setupMessage.textContent = '';

        try {

            await api(
                setupForm.dataset.apiUrl,
                {
                    method: 'PUT',
                    headers: {
                        'Content-Type': 'application/json'
                    },
                    body: JSON.stringify(payload)
                }
            );

            setupForm.reset();

            window.location.replace(
                setupForm.dataset.loginUrl
            );

        } catch (error) {

            setupMessage.textContent = error.message;

            saving = false;
            setupFields.disabled = false;
            setupSubmit.disabled = false;
        }
    });
}
