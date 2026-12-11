import react from '@vitejs/plugin-react';
import { defineConfig } from 'vite';

// The demo control center's console (#87). In Docker, nginx serves the build and forwards /api to demo-control.
export default defineConfig({ plugins: [react()] });
