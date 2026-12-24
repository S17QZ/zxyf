@echo off
rem Run the frontend UI smoke test (backend 8080 and frontend 5173 must be running)
cd /d "%~dp0..\zxyf-frontend"
call npm run smoke
