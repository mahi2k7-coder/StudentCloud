
// ============================================
// STUDENTCLOUD - DYNAMIC STUDENT MANAGEMENT
// ============================================

let allStudents = [];


// ============================================
// 1. LOAD STUDENTS FROM SPRING BOOT
// ============================================

async function loadStudents() {

    const table = document.getElementById("studentTable");

    table.innerHTML = `
        <tr>
            <td colspan="7" style="text-align:center;">
                Loading student records...
            </td>
        </tr>
    `;

    try {

        const response = await fetch("/api/students");

        if (!response.ok) {
            throw new Error("Unable to fetch student records.");
        }

        allStudents = await response.json();

        updateDepartmentFilter();

        applyFilters();

        refreshDashboard();

    } catch (error) {

        console.error(error);

        table.innerHTML = `
            <tr>
                <td colspan="7" style="text-align:center;">
                    Unable to load records. Check the server connection.
                </td>
            </tr>
        `;

    }
}


// ============================================
// 2. DISPLAY STUDENT RECORDS
// ============================================

function displayStudents(students) {

    const table = document.getElementById("studentTable");

    table.innerHTML = "";

    if (students.length === 0) {

        table.innerHTML = `
            <tr>
                <td colspan="7" style="text-align:center;">
                    No students found.
                </td>
            </tr>
        `;

        return;
    }

    students.forEach((student, index) => {

        const row = document.createElement("tr");

        // AUTOMATIC SERIAL NUMBER

        const values = [
            index + 1,
            student.name,
            student.email,
            student.department,
            student.age
        ];

        values.forEach(value => {

            const cell = document.createElement("td");

            cell.textContent = value ?? "";

            row.appendChild(cell);

        });


        // STATUS

        const statusCell = document.createElement("td");

        const status = document.createElement("span");

        status.className = "status";

        status.textContent = "Registered";

        statusCell.appendChild(status);

        row.appendChild(statusCell);


        // ACTION BUTTONS

        const actionCell = document.createElement("td");

        const editButton = document.createElement("button");

        editButton.className = "edit-btn";

        editButton.textContent = "Edit";

        editButton.addEventListener("click", () => {
            editStudent(student);
        });


        const deleteButton = document.createElement("button");

        deleteButton.className = "delete-btn";

        deleteButton.textContent = "Delete";

        deleteButton.addEventListener("click", () => {
            deleteStudent(student.id);
        });


        actionCell.appendChild(editButton);

        actionCell.appendChild(deleteButton);

        row.appendChild(actionCell);

        table.appendChild(row);

    });

}


// ============================================
// 3. UPDATE DEPARTMENT FILTER
// ============================================

function updateDepartmentFilter() {

    const filter = document.getElementById("departmentFilter");

    const selectedValue = filter.value;

    const departments = [
        ...new Set(
            allStudents.map(student => student.department)
        )
    ]
    .filter(Boolean)
    .sort();


    filter.innerHTML = `
        <option value="">All Departments</option>
    `;


    departments.forEach(department => {

        const option = document.createElement("option");

        option.value = department;

        option.textContent = department;

        filter.appendChild(option);

    });


    filter.value = departments.includes(selectedValue)
        ? selectedValue
        : "";

}


// ============================================
// 4. SEARCH, FILTER AND SORT
// ============================================

function applyFilters() {

    const searchValue = document
        .getElementById("searchStudent")
        .value
        .toLowerCase()
        .trim();


    const departmentValue = document
        .getElementById("departmentFilter")
        .value;


    const sortValue = document
        .getElementById("sortStudents")
        .value;


    let filteredStudents = allStudents.filter(student => {

        const searchableText = [

            student.name,

            student.email,

            student.department,

            student.id

        ].join(" ").toLowerCase();


        const matchesSearch =
            searchableText.includes(searchValue);


        const matchesDepartment =
            departmentValue === "" ||
            student.department === departmentValue;


        return matchesSearch && matchesDepartment;

    });


    if (sortValue === "name") {

        filteredStudents.sort((a, b) =>
            String(a.name).localeCompare(String(b.name))
        );

    }

    else if (sortValue === "name-desc") {

        filteredStudents.sort((a, b) =>
            String(b.name).localeCompare(String(a.name))
        );

    }

    else if (sortValue === "id") {

        filteredStudents.sort((a, b) =>
            a.id - b.id
        );

    }

    else if (sortValue === "id-desc") {

        filteredStudents.sort((a, b) =>
            b.id - a.id
        );

    }


    displayStudents(filteredStudents);

}


// ============================================
// 5. RESET FILTERS
// ============================================

function resetFilters() {

    document.getElementById("searchStudent").value = "";

    document.getElementById("departmentFilter").value = "";

    document.getElementById("sortStudents").value = "";

    applyFilters();

}


// ============================================
// 6. ADD STUDENT
// ============================================

document.getElementById("studentForm")
    .addEventListener("submit", async function(event) {

        event.preventDefault();

        const message = document.getElementById("formMessage");

        const student = {

            name: document.getElementById("name").value.trim(),

            email: document.getElementById("email").value.trim(),

            department: document.getElementById("department").value.trim(),

            age: Number(document.getElementById("age").value)

        };


        message.textContent = "Registering student...";

        message.style.color = "#E5C18F";


        try {

            const response = await fetch("/api/students", {

                method: "POST",

                headers: {
                    "Content-Type": "application/json"
                },

                body: JSON.stringify(student)

            });


            const result = await response.json().catch(() => ({}));


            if (!response.ok) {

                throw new Error(
                    Object.values(result).join(", ") ||
                    "Registration failed."
                );

            }


            message.textContent =
                "✓ Student registered successfully!";

            message.style.color = "#D0F477";

            this.reset();

            await loadStudents();

        }

        catch (error) {

            message.textContent = error.message;

            message.style.color = "#F18C78";

        }

    });


// ============================================
// 7. EDIT STUDENT
// ============================================

async function editStudent(student) {

    const name = prompt("Student Name:", student.name);

    if (name === null) return;


    const email = prompt("Email Address:", student.email);

    if (email === null) return;


    const department = prompt("Department:", student.department);

    if (department === null) return;


    const age = prompt("Age:", student.age);

    if (age === null) return;


    const updatedStudent = {

        name: name.trim(),

        email: email.trim(),

        department: department.trim(),

        age: Number(age)

    };


    if (

        !updatedStudent.name ||

        !updatedStudent.department ||

        !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(updatedStudent.email) ||

        !Number.isInteger(updatedStudent.age) ||

        updatedStudent.age < 16 ||

        updatedStudent.age > 60

    ) {

        alert("Please enter valid student details. Age must be 16–60.");

        return;

    }


    try {

        const response = await fetch(
            `/api/students/${student.id}`,
            {
                method: "PUT",

                headers: {
                    "Content-Type": "application/json"
                },

                body: JSON.stringify(updatedStudent)
            }
        );


        const result = await response.json().catch(() => ({}));


        if (!response.ok) {

            throw new Error(
                Object.values(result).join(", ") ||
                "Unable to update student."
            );

        }


        alert("Student updated successfully!");

        await loadStudents();

    }

    catch (error) {

        alert(error.message);

    }

}


// ============================================
// 8. DELETE STUDENT
// ============================================

async function deleteStudent(id) {

    const confirmation = confirm(
        "Are you sure you want to delete this student?"
    );


    if (!confirmation) return;


    try {

        const response = await fetch(
            `/api/students/${id}`,
            {
                method: "DELETE"
            }
        );


        if (!response.ok) {

            const result = await response.json().catch(() => ({}));

            throw new Error(
                Object.values(result).join(", ") ||
                "Unable to delete student."
            );

        }


        alert("Student deleted successfully!");

        await loadStudents();

    }

    catch (error) {

        alert(error.message);

    }

}


// ============================================
// 9. REFRESH DASHBOARD STATISTICS
// ============================================

function refreshDashboard() {

    const total = allStudents.length;

    // TOTAL STUDENTS

    document.getElementById("totalStudents").textContent = total;


    // UNIQUE DEPARTMENTS

    const departments = new Set(

        allStudents
            .map(student => student.department)
            .filter(Boolean)

    );


    document.getElementById("totalDepartments").textContent =
        departments.size;


    // ACTIVE STUDENTS

    // No separate active/inactive field exists yet.

    document.getElementById("activeStudents").textContent =
        total;


    // DEPARTMENTS REPRESENTED

    // Course management is not implemented yet.

    document.getElementById("totalCourses").textContent =
        departments.size;

}


// ============================================
// 10. EVENT LISTENERS
// ============================================

document.getElementById("searchStudent")
    .addEventListener("input", applyFilters);


document.getElementById("departmentFilter")
    .addEventListener("change", applyFilters);


document.getElementById("sortStudents")
    .addEventListener("change", applyFilters);


document.getElementById("resetFilters")
    .addEventListener("click", resetFilters);


// ============================================
// 11. INITIALIZE DASHBOARD
// ============================================

document.addEventListener("DOMContentLoaded", function() {

    loadStudents();

});
