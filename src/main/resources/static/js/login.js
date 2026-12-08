const googleLoginButton =
    document.getElementById('google-login-button');

const rememberMe =
    document.getElementById('remember-me');

if (googleLoginButton && rememberMe) {

    googleLoginButton.addEventListener('click', () => {

        const url = new URL(
            googleLoginButton.dataset.url,
            window.location.origin
        );

        url.searchParams.set(
            'remember-me',
            String(rememberMe.checked)
        );

        window.location.assign(url.toString());
    });
}