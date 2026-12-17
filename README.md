# CampusBite – Smart Campus Canteen & Token Billing System

Desktop Java 21 + Java Swing (FlatLaf) + SQLite + JDBC application built with Maven Wrapper (`mvnw`).

## Running the Application (No Global Maven Required)

```powershell
# Compile & run all unit/integration tests
.\mvnw.cmd test

# Launch CampusBite GUI
.\mvnw.cmd exec:java

# Launch with CLI options (--role=, --db=, --seed-demo, --oop-demo)
.\mvnw.cmd exec:java "-Dexec.args=--role=student --seed-demo --oop-demo"
```

## Demo Accounts
- **Student:** `student1` / `pass123` (or `student2` / `pass123`)
- **Admin:** `admin` / `admin123`
