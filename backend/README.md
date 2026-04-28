# Student Portfolio Spring Boot Backend

This backend is matched to the existing React frontend API client:

```text
http://localhost:8080/api
```

## Run

Install Maven, then run:

```bash
mvn spring-boot:run
```

The server starts on port `8080`.

## Seed Logins

| Role | Email | Password |
| --- | --- | --- |
| Admin | admin@college.edu | admin123 |
| Faculty | sarah@college.edu | faculty123 |
| Faculty | mark@college.edu | faculty123 |
| Student | arjun@student.edu | student123 |
| Student | priya@student.edu | student123 |
| Student | ravi@student.edu | student123 |

## Endpoints

- `POST /api/login`
- `POST /api/register`
- `GET /api/users`
- `DELETE /api/users/{id}`
- `GET /api/projects`
- `GET /api/projects/student/{studentId}`
- `POST /api/projects`
- `PUT /api/projects/{id}`
- `GET /api/errors`
- `POST /api/errors`
- `PUT /api/errors/{id}/resolve`
- `DELETE /api/errors/resolved`

Data is stored in memory for easy demo use.
