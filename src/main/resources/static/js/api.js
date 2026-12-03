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
        throw new Error('CSRF token unavailable. Reload the page.');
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
        throw new Error('Session expired. Please sign in again.');
    }

    if (!response.ok) {
        const error = new Error(`Request failed (${response.status})`);
        error.status = response.status;
        throw error;
    }

    if (response.status === 204) {
        return null;
    }

    return response.json();
}