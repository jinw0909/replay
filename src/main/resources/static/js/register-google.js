const registerForm =
    document.getElementById('register-form');

const registerMessage =
    document.getElementById('register-message');

const registerSubmit =
    document.getElementById('register-submit');

let submitting = false;

registerForm.addEventListener('submit', async event => {

    event.preventDefault();

    if (submitting) {
        return;
    }

    registerMessage.hidden = true;

    const request = {
        username: document.getElementById('username').value.trim(),
        nickname: document.getElementById('nickname').value.trim()
    };

    submitting = true;
    registerSubmit.disabled = true;

    try {

        await api(registerForm.dataset.url, {
            method: 'POST',
            body: JSON.stringify(request)
        });

        window.location.replace(
            registerForm.dataset.successUrl
        );

    } catch (error) {

        registerMessage.textContent = error.message;
        registerMessage.hidden = false;

    } finally {

        submitting = false;
        registerSubmit.disabled = false;
    }
});
const registerCancel =
    document.getElementById('register-cancel');

registerCancel.addEventListener('click', async event => {

    event.preventDefault();

    if (submitting) {
        return;
    }

    submitting = true;
    registerSubmit.disabled = true;
    registerMessage.hidden = true;

    try {

        await api(registerCancel.dataset.url, {
            method: 'POST'
        });

        window.location.replace(registerCancel.href);

    } catch (error) {

        registerMessage.textContent = error.message;
        registerMessage.hidden = false;

    } finally {

        submitting = false;
        registerSubmit.disabled = false;
    }
});
