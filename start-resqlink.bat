@echo off
setlocal
cd /d "%~dp0"

if /i "%~1"=="docker" goto docker_up
if /i "%~1"=="local" goto local_up
if /i "%~1"=="stop" goto docker_down

:menu
cls
echo ============================================
echo            ResQLink Server Launcher
echo ============================================
echo.
echo   [1] Start all servers with Docker Compose (Recommended)
echo   [2] Start all servers locally (3x Spring Boot + Angular)
echo   [3] Stop Docker Compose containers
echo   [4] Exit
echo.
set /p choice="Select an option (1-4): "

if "%choice%"=="1" goto docker_up
if "%choice%"=="2" goto local_up
if "%choice%"=="3" goto docker_down
if "%choice%"=="4" exit /b 0

echo.
echo Invalid choice. Please enter 1, 2, 3, or 4.
timeout /t 2 >nul
goto menu

:docker_up
echo.
echo Checking Docker daemon...
docker info >nul 2>&1
if errorlevel 1 (
    echo [ERROR] Docker daemon is not running.
    echo Please start Docker Desktop first, wait until it is ready, then try again.
    pause
    exit /b 1
)

echo Starting ResQLink with Docker Compose...
docker compose up --build
if errorlevel 1 (
    echo.
    echo [ERROR] Docker Compose failed.
    pause
    exit /b 1
)
goto :eof

:local_up
echo.
if exist "C:\Users\Adem\.jdks\ms-21.0.10\bin\java.exe" (
    set "JAVA_HOME=C:\Users\Adem\.jdks\ms-21.0.10"
    set "PATH=C:\Users\Adem\.jdks\ms-21.0.10\bin;%PATH%"
    echo Using JDK 21: %JAVA_HOME%
) else (
    echo [WARN] JDK 21 not found at C:\Users\Adem\.jdks\ms-21.0.10. Using system Java.
)

netstat -an | findstr ":3306 " | findstr "LISTENING" >nul 2>&1
if errorlevel 1 (
    echo.
    echo [WARN] Nothing is listening on port 3306 ^(MySQL^).
    echo        Make sure MySQL ^(e.g. WAMP wampmysqld64^) is running with database "resqlink_requests".
    echo.
)

echo Launching services in separate windows...
echo.

start "ResQLink - Request Service (8080)" /D "%~dp0ResQLink" cmd /k "mvnw.cmd spring-boot:run"
start "ResQLink - Offer Service (8081)" /D "%~dp0offer-service" cmd /k "mvnw.cmd spring-boot:run"
start "ResQLink - Auth Service (8082)" /D "%~dp0auth-service" cmd /k "mvnw.cmd spring-boot:run"
start "ResQLink - Frontend (4200)" /D "%~dp0resqlink-frontend" cmd /k "npm start -- --proxy-config proxy.conf.json"

echo All 4 server windows have been launched:
echo   - Request Service : http://localhost:8080
echo   - Offer Service   : http://localhost:8081
echo   - Auth Service    : http://localhost:8082
echo   - Angular Frontend: http://localhost:4200
echo.
pause
goto :eof

:docker_down
echo.
echo Stopping Docker Compose containers...
docker compose down
pause
goto :eof
