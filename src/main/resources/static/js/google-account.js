const googleLinkForm =
    document.getElementById('google-link-form');

if (googleLinkForm) {

    const googleLinkFields =
        document.getElementById('google-link-fields');

    const googleLinkButton =
        document.getElementById('google-link-button');

    const googleLinkMessage =
        document.getElementById('google-link-message');

    const googlePassword =
        document.getElementById('google-current-password');

    let linking = false;

    googleLinkForm.addEventListener('submit', async event => {

        event.preventDefault();

        if (linking) return;

        const request = {
            currentPassword: googlePassword.value
        };

        linking = true;

        googleLinkFields.disabled = true;
        googleLinkButton.disabled = true;
        googleLinkMessage.textContent = '';

        try {

            const response = await api(
                googleLinkForm.dataset.apiUrl,
                {
                    method: 'POST',
                    body: JSON.stringify(request)
                }
            );

            googleLinkForm.reset();

            window.location.assign(
                response.authorizationUrl
            );

        } catch (error) {

            googleLinkMessage.textContent = error.message;

            linking = false;

            googleLinkFields.disabled = false;
            googleLinkButton.disabled = false;
        }
    });
}

const googleUnlinkForm =
    document.getElementById('google-unlink-form');

if (googleUnlinkForm) {

    const googleUnlinkFields =
        document.getElementById('google-unlink-fields');

    const googleUnlinkButton =
        document.getElementById('google-unlink-button');

    const googleUnlinkMessage =
        document.getElementById('google-unlink-message');

    const googleUnlinkPassword =
        document.getElementById('google-unlink-password');

    let unlinking = false;

    googleUnlinkForm.addEventListener('submit', async event => {

        event.preventDefault();

        if (unlinking) return;

        const request = {
            currentPassword: googleUnlinkPassword.value
        };

        unlinking = true;

        googleUnlinkFields.disabled = true;
        googleUnlinkButton.disabled = true;
        googleUnlinkMessage.textContent = '';

        try {

            await api(
                googleUnlinkForm.dataset.apiUrl,
                {
                    method: 'POST',
                    body: JSON.stringify(request)
                }
            );

            googleUnlinkForm.reset();

            window.location.replace(
                googleUnlinkForm.dataset.loginUrl
            );

        } catch (error) {

            googleUnlinkMessage.textContent = error.message;

            unlinking = false;

            googleUnlinkFields.disabled = false;
            googleUnlinkButton.disabled = false;
        }
    });
}