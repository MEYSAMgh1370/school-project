# Dashboard analytics

Status: implemented.

The selected school's dashboard shows an attendance trend to users with ATTENDANCE and ATTENDANCE_VIEW_ALL, and course grades to students and linked guardians. Cards use the existing dashboard, with stacked content on phones and readable values alongside chart bars.

- Attendance uses the last 30 school-local calendar days clipped to the current academic year. Each day uses recorded roll rosters as its denominator, including rolls explicitly captured for an empty class. Excused absences count as absent and late entries count as present. Floor the attendance percentage and show roll coverage. Days with no denominator appear as gaps. The heading links directly to the attendance report.
- Roll coverage uses the classes known to exist on the school-local date, including any class with an explicit roll that day. A class added later without a roll for that day cannot lower past coverage. Existing classes are known to exist from the migration day. For earlier days where a class has no recorded creation date or roll, show the roll count and say the total is unavailable.
- Grades use the current academic year and existing self-service authorization. Compare numeric scores on the 0–20 scale by class, course and term. Show descriptive grades by label. A missing grade is blank and a recorded zero is visible.
- The current tuition percentage continues to use FINANCE_VIEW_ALL. Dashboard amounts depend on the monetary-unit decision.

Attendance owns the bounded trend endpoint, academic owns grade data, and web composes the dashboard. School changes clear data from the previous school. Verify permission, roll coverage, missing data, and school changes through real routes and the dashboard.
