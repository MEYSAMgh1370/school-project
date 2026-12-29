// fetch مشترکِ صفحه‌های حضور و غیاب و تقویم مدرسه: هدرِ X-School-ID روی هر فراخوانی، X-XSRF-TOKEN روی
// نوشتن، و همان تفکیکِ دولایه‌ی 403 که finance.js/timetable.js دارند (classifyError):
//   - ماژول پس‌گرفته‌شده (module-not-entitled) یا مجوزِ نداشته (permission-denied) → blocking: بدنه‌ی صفحه بسته می‌شود
//   - هر خطای دیگر (از جمله 403ِ attendance-past-edit-not-allowed و attendance-not-your-class) → پیامِ خودِ سرور
//     در ناحیه‌ی خطا، صفحه باز می‌ماند
// خطا Error است با blocking (true/false)؛ نبودِ blocking یعنی خطای شبکه (fetch خودش پرتاب کرد).
window.SchoolApi = (function () {
    function csrfToken() {
        const match = document.cookie.match(/(?:^|;\s*)XSRF-TOKEN=([^;]*)/);
        return match ? decodeURIComponent(match[1]) : '';
    }

    // messages: { entitled, denied } - متنِ هر دو مسدودسازی که مخصوصِ هر صفحه است
    async function classifyError(response, messages) {
        try {
            const body = await response.json();
            const type = body.type || '';
            if (type.endsWith('module-not-entitled')) {
                return { blocking: true, message: messages.entitled };
            }
            if (type.endsWith('permission-denied')) {
                return { blocking: true, message: messages.denied };
            }
            return { blocking: false, type, field: body.field, message: body.detail || body.title || 'خطایی رخ داد.' };
        } catch (e) {
            return { blocking: false, message: 'خطایی رخ داد. (' + response.status + ')' };
        }
    }

    async function request(schoolId, method, url, body, messages, { binary = false, signal } = {}) {
        const headers = { 'X-School-ID': schoolId };
        if (method !== 'GET') {
            headers['X-XSRF-TOKEN'] = csrfToken();
        }
        const multipart = body instanceof FormData;
        if (body !== undefined && !multipart) {
            headers['Content-Type'] = 'application/json';
        }
        const response = await fetch(url, {
            method,
            headers,
            signal,
            body: multipart ? body : JSON.stringify(body)
        });
        if (!response.ok) {
            if (response.status === 403 && response.headers.get('X-CSRF-Rejected') === 'true') {
                throw Object.assign(new Error('اعتبار درخواست پایان یافته است. دوباره تلاش کنید.'), {
                    status: 403, blocking: false, csrfRejected: true
                });
            }
            const classified = await classifyError(response, messages);
            const error = new Error(classified.message);
            error.blocking = classified.blocking;
            // برای صفحه‌هایی که متن را بر اساس نوعِ ProblemDetail خودشان می‌سازند (bale-bot.js)
            error.status = response.status;
            error.type = classified.type || '';
            error.field = classified.field;
            throw error;
        }
        if (binary) return response.blob();
        return response.status === 204 ? null : response.json();
    }

    // پیامِ خطا برای نمایش: خطای شبکه (بدونِ blocking) متنِ ثابت می‌گیرد
    function messageOf(error) {
        return error.blocking !== undefined ? error.message : 'ارتباط با سرور برقرار نشد.';
    }

    return { csrfToken, classifyError, request, messageOf };
})();
