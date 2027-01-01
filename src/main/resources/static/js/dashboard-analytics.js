document.addEventListener('alpine:init', () => {
    const attendanceMessages = {
        entitled: 'ماژول حضور و غیاب برای این مدرسه فعال نیست.',
        denied: 'برای مشاهدهٔ گزارش حضور و غیاب از مدیر مدرسه دسترسی بگیرید.'
    };

    function analyticsCard(path, allows, transform, messages = {}) {
        return {
            schoolId: null,
            rows: [],
            loading: false,
            error: '',
            requestId: 0,
            page: 0,

            selectSchool() {
                const nav = this.$store.nav;
                const { selectedSchoolId } = nav;
                const schoolId = selectedSchoolId && allows(this.$root, selectedSchoolId, nav)
                    ? selectedSchoolId : null;
                if (this.schoolId === schoolId) {
                    return;
                }
                this.schoolId = schoolId;
                this.load();
            },

            async load() {
                const schoolId = this.schoolId;
                const requestId = ++this.requestId;
                this.rows = [];
                this.page = 0;
                this.error = '';
                this.loading = Boolean(schoolId);
                if (!schoolId) {
                    return;
                }
                try {
                    const url = path(this.$root, schoolId);
                    const values = url ? await SchoolApi.request(schoolId, 'GET', url, undefined, messages) : [];
                    if (requestId === this.requestId) {
                        this.rows = transform(values, this.$root, schoolId);
                    }
                } catch (error) {
                    if (requestId === this.requestId) {
                        this.error = SchoolApi.messageOf(error);
                    }
                } finally {
                    if (requestId === this.requestId) {
                        this.loading = false;
                    }
                }
            }
        };
    }

    function gradeYear(root, schoolId) {
        return root.querySelector(`[data-grade-trend-school="${schoolId}"]`)?.dataset.year;
    }

    function gradeRows(grades, root, schoolId) {
        const wardNames = new Map(
            Array.from(root.querySelectorAll(`[data-grade-trend-ward][data-school="${schoolId}"]`),
                (node) => [Number(node.dataset.gradeTrendWard), node.dataset.name])
        );
        const byStudent = new Map();
        const year = gradeYear(root, schoolId);
        grades.filter((grade) => grade.academicYear === year).forEach((grade) => {
            if (!byStudent.has(grade.studentId)) {
                byStudent.set(grade.studentId, new Map());
            }
            const courses = byStudent.get(grade.studentId);
            const key = `${grade.classId}:${grade.courseId ?? 'overall'}`;
            if (!courses.has(key)) {
                courses.set(key, {
                    key,
                    classId: grade.classId,
                    label: grade.courseName || 'نمرهٔ کل',
                    grades: {}
                });
            }
            courses.get(key).grades[grade.term] = grade;
        });
        return Array.from(byStudent, ([id, byCourse]) => {
            const courses = Array.from(byCourse.values());
            const multipleClasses = new Set(courses.map((course) => course.classId)).size > 1;
            return {
                id,
                ward: wardNames.has(id),
                label: wardNames.get(id) || 'نمره‌های من',
                multipleClasses,
                courses: courses.sort((a, b) => a.classId - b.classId || a.label.localeCompare(b.label, 'fa'))
                    .map((course) => ({
                        ...course,
                        terms: [termValue('نوبت اول', course.grades.FIRST), termValue('نوبت دوم', course.grades.SECOND)]
                    }))
            };
        });
    }

    function termValue(label, grade) {
        const score = grade?.scheme === 'NUMERIC' ? grade.numericScore : null;
        const descriptive = grade?.scheme === 'DESCRIPTIVE' ? GradeLabels.descriptive[grade.descriptiveLevel] : null;
        return { label, score, value: score == null ? descriptive || '—' : Calendar.digits(score) + ' از ' + Calendar.digits(20) };
    }

    Alpine.data('dashboardAttendanceTrend', () => ({
        ...analyticsCard(
            (_, schoolId) => `/api/admin/schools/${schoolId}/attendance/report/trend`,
            (root, schoolId, nav) => nav.permissions.includes('ATTENDANCE_VIEW_ALL')
                && Boolean(root.querySelector(`[data-attendance-trend-school="${schoolId}"]`)),
            (rows) => rows,
            attendanceMessages
        ),

        distribution: false,
        // The attendance API counts late arrivals as present. An unrecorded day has no denominator.
        totals(rows) {
            return rows.reduce((sum, row) => {
                if (row.presentPercent == null || !row.expected) return sum;
                sum.expected += row.expected;
                sum.present += row.expected - row.absent;
                sum.excused += row.excusedAbsent;
                sum.absent += row.absent - row.excusedAbsent;
                sum.days++;
                return sum;
            }, { expected: 0, present: 0, excused: 0, absent: 0, days: 0 });
        },
        get summary() {
            return this.totals(this.distribution ? this.rows : this.days);
        },
        segments(total) {
            if (!total.expected) return [];
            return ['present', 'excused', 'absent'].map((key, index) => ({
                key, label: ['حاضر', 'غیبت موجه', 'غیبت غیرموجه'][index],
                count: total[key], width: 100 * total[key] / total.expected
            }));
        },
        get days() {
            const end = this.rows.length - this.page * 7;
            return this.rows.slice(Math.max(0, end - 7), end);
        },

        dayName(iso) {
            return new Intl.DateTimeFormat(document.documentElement.lang, { weekday: 'short', timeZone: 'UTC' })
                .format(new Date(iso + 'T00:00:00Z'));
        },

        coverage(row) {
            if (!row.schoolDay) {
                return 'روز غیردرسی';
            }
            if (row.classesTotal == null) {
                return Calendar.digits(row.classesTaken) + ' کلاس ثبت شده، تعداد کل کلاس‌ها در این روز مشخص نیست';
            }
            if (row.classesTotal === 0) {
                return 'کلاسی تعریف نشده است';
            }
            return Calendar.digits(row.classesTaken) + ' از ' + Calendar.digits(row.classesTotal) + ' کلاس ثبت شده';
        }
    }));

    // Keep overall marks separate from individual courses. Weight each term by recorded
    // scores so a small class cannot contribute as much as a large one by accident.
    function gradeSeries(rows) {
        const courses = rows.filter(row => row.courseId != null);
        return courses.length ? courses : rows;
    }

    function averagePoints(rows, byTerm) {
        const series = gradeSeries(rows);
        const groups = new Map();
        for (const row of series) {
            const key = byTerm ? row.term : row.courseId;
            if (!groups.has(key)) {
                const term = row.term === 'FIRST' ? 'نوبت اول' : 'نوبت دوم';
                const course = row.courseId == null ? 'نمرهٔ کل' : row.courseName;
                const grade = byTerm || row.gradeLevel == null ? '' : 'پایه ' + Calendar.digits(row.gradeLevel);
                groups.set(key, { label: byTerm ? term : course, grade, total: 0, count: 0 });
            }
            const group = groups.get(key);
            group.total += row.average * row.observations;
            group.count += row.observations;
        }
        const keys = byTerm ? ['FIRST', 'SECOND'].filter(key => groups.has(key)) : [...groups.keys()];
        return keys.map(key => {
            const group = groups.get(key);
            return { label: group.label, grade: group.grade, score: Number((group.total / group.count).toFixed(2)) };
        });
    }

    Alpine.data('dashboardGradeAverages', () => ({
        ...analyticsCard(
            (root, id) => '/api/admin/schools/' + id + '/grades/averages?academicYear='
                + encodeURIComponent(gradeYear(root, id)),
            (root, id, nav) => nav.selectedRole === 'SCHOOL_ADMIN' && nav.permissions.includes('GRADES_EDIT')
                && Boolean(gradeYear(root, id)),
            rows => rows,
            { entitled: 'بخش آموزش این مدرسه فعال نیست.', denied: 'دسترسی به دفتر نمرات لازم است.' }
        ),
        byTerm: false,
        get points() {
            return averagePoints(this.rows, this.byTerm);
        },
        get visiblePoints() {
            return this.points.slice(this.page * 6, this.page * 6 + 6);
        },
        get summary() {
            const series = gradeSeries(this.rows);
            const count = series.reduce((sum, row) => sum + row.observations, 0);
            const total = series.reduce((sum, row) => sum + row.average * row.observations, 0);
            return { count, average: count ? Number((total / count).toFixed(2)) : null };
        },
        get line() {
            const points = this.visiblePoints;
            const step = 600 / points.length;
            // Horizontal tangents at each point keep the curve between the recorded scores.
            return points.map((point, index) => {
                const x = (index + 0.5) * step;
                const y = 160 - point.score * 8;
                if (!index) return 'M' + x + ' ' + y;
                const middle = index * step;
                return 'C' + middle + ' ' + (160 - points[index - 1].score * 8) + ' ' + middle + ' ' + y + ' ' + x + ' ' + y;
            }).join(' ');
        },
        setView(byTerm) {
            this.byTerm = byTerm;
            this.page = 0;
        }
    }));

    Alpine.data('dashboardGradeTrend', () => ({
        get visibleStudents() {
            const nav = this.$store.nav;
            return this.rows.filter(student => nav.selectedRole === 'PARENT'
                ? student.ward && student.id === nav.wardId : !student.ward);
        },
        ...analyticsCard(
            (root, schoolId) => gradeYear(root, schoolId) ? `/api/me/schools/${schoolId}/grades` : null,
            (_, __, nav) => ['STUDENT', 'PARENT'].includes(nav.selectedRole),
            gradeRows
        )
    }));
});
