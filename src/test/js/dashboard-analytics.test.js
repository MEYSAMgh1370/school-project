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

test('attendance starts on the last seven days, covers all 30, and resets on a school change', async () => {
    const page = components.dashboardAttendanceTrend();
    page.$store = { nav: { selectedSchoolId: 1, permissions: ['ATTENDANCE_VIEW_ALL'] } };
    page.$root = { querySelector: () => ({}) };
    global.SchoolApi.request = async () => Array.from({ length: 30 }, (_, i) => ({ day: i + 1 }));
    page.selectSchool();
    await Promise.resolve();
    assert.deepEqual(page.days.map(row => row.day), [24, 25, 26, 27, 28, 29, 30]);
    page.page = 4;
    assert.deepEqual(page.days.map(row => row.day), [1, 2]);
    page.$store.nav.selectedSchoolId = 2;
    page.selectSchool();
    assert.equal(page.page, 0);
    assert.deepEqual(page.days, []);
});

test('admin chart averages by observation, excludes double counting overall marks and resets on role change', async () => {
    const page = components.dashboardGradeAverages();
    page.$store = { nav: { selectedSchoolId: 4, selectedRole: 'SCHOOL_ADMIN', permissions: ['GRADES_EDIT'] } };
    page.$root = { querySelector: () => ({ dataset: { year: '1405-1406' } }) };
    const calls = [];
    global.SchoolApi.request = async (id, method, url) => {
        calls.push(url);
        return [
            { courseId: 7, courseName: 'علوم', gradeLevel: 4, term: 'FIRST', average: 0, observations: 1 },
            { courseId: 7, courseName: 'علوم', gradeLevel: 4, term: 'SECOND', average: 20, observations: 3 },
            { courseId: 8, courseName: 'ریاضی', gradeLevel: 4, term: 'FIRST', average: 16, observations: 1 },
            { courseId: null, term: 'FIRST', average: 19, observations: 5 }
        ];
    };
    page.selectSchool();
    await Promise.resolve();
    assert.deepEqual(page.points.map(p => p.score), [15, 16]);
    assert.deepEqual(page.points.map(p => [p.label, p.grade]), [['علوم', 'پایه 4'], ['ریاضی', 'پایه 4']]);
    page.setView(true);
    assert.deepEqual(page.points.map(p => p.score), [8, 20]);
    assert.deepEqual(page.points.map(p => p.grade), ['', '']);
    assert.match(page.line, /^M150 96 C300 96 300 0 450 0$/);
    page.$store.nav.selectedRole = 'STUDENT';
    page.selectSchool();
    assert.deepEqual(page.points, []);
    assert.deepEqual(calls, ['/api/admin/schools/4/grades/averages?academicYear=1405-1406']);
});

test('attendance uses recorded person-days and distinguishes zero presence from no denominator', () => {
    const page = components.dashboardAttendanceTrend();
    page.rows = [
        { expected: 5, absent: 5, excusedAbsent: 2, presentPercent: 0 },
        { expected: 0, absent: 0, excusedAbsent: 0, presentPercent: null },
        { expected: 15, absent: 1, excusedAbsent: 1, presentPercent: 93 }
    ];
    assert.deepEqual(page.summary, { expected: 20, present: 14, excused: 3, absent: 3, days: 2 });
    assert.deepEqual(page.segments(page.summary).map(part => part.width), [70, 15, 15]);
    assert.deepEqual(page.segments(page.totals([page.rows[1]])), []);
    page.rows.push(...Array(7).fill(page.rows[1]));
    assert.equal(page.summary.expected, 0);
    page.distribution = true;
    assert.equal(page.summary.expected, 20);
});

test('year comparison is weighted, includes all course pages and does not count overall marks twice', () => {
    const page = components.dashboardGradeAverages();
    page.rows = Array.from({ length: 7 }, (_, i) => ({
        courseId: i + 1, term: 'FIRST', courseName: 'درس', gradeLevel: 1,
        observations: i === 6 ? 6 : 1, average: i === 6 ? 20 : 0
    }));
    page.rows.push({ courseId: null, observations: 30, average: 19, term: 'FIRST' });
    assert.deepEqual(page.summary, { average: 10, count: 12 });
    assert.equal(page.visiblePoints.length, 6);
    page.page = 1;
    assert.equal(page.visiblePoints.length, 1);
    assert.equal(page.summary.average, 10);
    page.setView(true);
    assert.equal(page.page, 0);
    assert.equal(page.points[0].score, 10);
});

test('personal grades follow the child selection and exclude wards from the student role', () => {
    const page = components.dashboardGradeTrend();
    const nav = { selectedRole: 'PARENT', wardId: 7 };
    page.$store = { nav };
    page.rows = [{ id: 7, ward: true }, { id: 8, ward: true }, { id: 9, ward: false }];
    assert.deepEqual(page.visibleStudents, [page.rows[0]]);
    nav.wardId = 8;
    assert.deepEqual(page.visibleStudents, [page.rows[1]]);
    nav.wardId = null;
    assert.deepEqual(page.visibleStudents, []);
    nav.selectedRole = 'STUDENT';
    assert.deepEqual(page.visibleStudents, [page.rows[2]]);
});
