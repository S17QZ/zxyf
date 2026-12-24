@echo off
rem Start the frontend dev server (Vite, port 5173)
cd /d "%~dp0..\zxyf-frontend"
if not exist "node_modules" call npm install
call npm run dev
