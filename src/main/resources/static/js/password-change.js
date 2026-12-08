const passwordForm =
    document.getElementById('password-form');

const passwordFields =
    document.getElementById('password-fields');

const passwordMessage =
    document.getElementById('password-message');

const passwordSaveButton =
    document.getElementById('password-save-button');

let saving = false;

passwordForm.addEventListener('submit', async event => {

    event.preventDefault();

    if (saving) return;

    const request = {

        currentPassword:
        document.getElementById('current-password').value,

        newPassword:
        document.getElementById('new-password').value,

        confirmPassword:
        document.getElementById('confirm-password').value
    };

    saving = true;

    passwordFields.disabled = true;
    passwordSaveButton.disabled = true;
    passwordMessage.textContent = '';

    try {

        await api(passwordForm.dataset.apiUrl, {
            method: 'PUT',
            body: JSON.stringify(request)
        });

        passwordForm.reset();

        window.location.replace(
            passwordForm.dataset.loginUrl
        );

    } catch (error) {

        passwordMessage.textContent = error.message;

        saving = false;

        passwordFields.disabled = false;
        passwordSaveButton.disabled = false;
    }
});