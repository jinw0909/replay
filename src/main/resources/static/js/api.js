function getCsrfHeaders() {

    const headerName = document.querySelector(
        'meta[name="_csrf_header"]'
    )?.content;

    let token = document.querySelector(
        'meta[name="_csrf"]'
    )?.content;

    // Local: Spring Security csrf.spa()
    if (headerName === 'X-XSRF-TOKEN') {

        const cookie = document.cookie
            .split('; ')
            .find(value => value.startsWith('XSRF-TOKEN='));

        token = cookie
            ? decodeURIComponent(cookie.substring('XSRF-TOKEN='.length))
            : null;
    }

    if (!headerName || !token) {
        throw new Error(window.apiMessages.csrf);
    }

    return {
        [headerName]: token
    };
}

async function api(url, options = {}) {

    const method = options.method || 'GET';

    const headers = {
        'Accept': 'application/json',
        ...options.headers
    };

    if (!['GET', 'HEAD'].includes(method.toUpperCase())) {
        Object.assign(headers, getCsrfHeaders());
    }

    if (options.body
        && !(options.body instanceof FormData)) {

        headers['Content-Type'] = 'application/json';
    }

    const response = await fetch(url, {
        ...options,
        headers,
        credentials: 'same-origin',
        cache: 'no-store'
    });

    if (response.redirected || response.status === 401) {
        throw new Error(window.apiMessages.session);
    }

    if (!response.ok) {

        let message =
            `${window.apiMessages.request} (${response.status})`;

        let code = null;

        try {

            const body = await response.json();

            if (typeof body?.code === 'string'
                && body.code.startsWith('error.')
                && typeof body.message === 'string') {

                code = body.code;
                message = body.message;
            }

        } catch (ignored) {
            // Use the default localized error message.
        }

        const error = new Error(message);

        error.status = response.status;
        error.code = code;

        throw error;
    }

    if (response.status === 204) {
        return null;
    }

    const body = await response.text();

    return body ? JSON.parse(body) : null;
}