const test = require('node:test');
const assert = require('node:assert/strict');

const components = {};
global.document = { addEventListener: (_, initialize) => initialize() };
global.Alpine = { data: (name, factory) => { components[name] = factory; } };
global.Calendar = { digits: String };
global.GradeLabels = { descriptive: { GOOD: 'خوب' } };
global.SchoolApi = { messageOf: (error) => error.message };
require('../../main/resources/static/js/dashboard-analytics.js');

test('grade rows preserve zero, blank terms, descriptive levels, linked children, and year scope', async () => {
    const page = components.dashboardGradeTrend();
    page.$store = { nav: { selectedSchoolId: 1, selectedRole: 'PARENT' } };
    page.$root = {
        querySelector: () => ({ dataset: { year: '1405-1406' } }),
        querySelectorAll: () => [{ dataset: { gradeTrendWard: '45', name: 'لیلا' } }]
    };

    const grade = { studentId: 45, classId: 2, courseId: 3, courseName: 'ریاضی', academicYear: '1405-1406' };
    global.SchoolApi.request = async (schoolId, method, url) => {
        assert.deepEqual([schoolId, method, url], [1, 'GET', '/api/me/schools/1/grades']);
        return [
            { ...grade, term: 'FIRST', scheme: 'NUMERIC', numericScore: 0 },
            { ...grade, term: 'SECOND', scheme: 'NUMERIC', numericScore: 10, academicYear: '1404-1405' },
            { ...grade, term: 'SECOND', courseId: 4, courseName: 'فارسی', scheme: 'DESCRIPTIVE',
                descriptiveLevel: 'GOOD' }
        ];
    };

    page.selectSchool();
    await Promise.resolve();
    const [student] = page.rows;
    assert.equal(student.label, 'لیلا');
    const numeric = student.courses.find((course) => course.label === 'ریاضی');
    const descriptive = student.courses.find((course) => course.label === 'فارسی');
    assert.deepEqual(numeric.terms.map(({ score, value }) => [score, value]), [[0, '0 از 20'], [null, '—']]);
    assert.deepEqual(descriptive.terms.map(({ score, value }) => [score, value]), [[null, '—'], [null, 'خوب']]);
});

test('changing school drops earlier attendance results and honors the selected role permission', async () => {
    const page = components.dashboardAttendanceTrend();
    page.$store = { nav: { selectedSchoolId: 1, permissions: ['ATTENDANCE_VIEW_ALL'] } };
    page.$root = { querySelector: () => ({}) };

    let finishFirst;
    const firstSchool = new Promise((resolve) => { finishFirst = resolve; });
    const currentRows = [{ day: '2026-12-01', presentPercent: 0 }];
    global.SchoolApi.request = (schoolId) => schoolId === 1 ? firstSchool : Promise.resolve(currentRows);

    page.selectSchool();
    page.$store.nav.selectedSchoolId = 2;
    page.selectSchool();
    assert.deepEqual(page.rows, []);
    await Promise.resolve();
    assert.deepEqual(page.rows, currentRows);

    finishFirst([{ day: '2026-11-30', presentPercent: 100 }]);
    await firstSchool;
    assert.deepEqual(page.rows, currentRows);
    page.$store.nav.permissions = [];
    page.selectSchool();
    assert.deepEqual(page.rows, []);
    assert.equal(page.schoolId, null);
});

test('historical coverage shows the recorded count when the total is unknown', () => {
    const page = components.dashboardAttendanceTrend();
    assert.equal(page.coverage({ schoolDay: true, classesTaken: 2, classesTotal: null }),
        '2 کلاس ثبت شده، تعداد کل کلاس‌ها در این روز مشخص نیست');
});
