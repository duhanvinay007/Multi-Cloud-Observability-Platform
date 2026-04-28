# Cloud Metrics Dashboard - Frontend

A beautiful, modern React dashboard for visualizing GCP and Azure cloud metrics.

## Features

- 🎨 Modern, responsive UI with Tailwind CSS
- 📊 Interactive charts using Recharts
- 🔄 Real-time metrics updates
- ☁️ Support for both GCP and Azure
- 🌙 Dark mode support
- 📱 Mobile-friendly design

## Setup

1. Install dependencies:
```bash
npm install
```

2. Create a `.env` file (or use the default):
```
VITE_API_BASE_URL=http://localhost:8080/api
```

3. Start the development server:
```bash
npm run dev
```

The app will be available at `http://localhost:5173`

## Build for Production

```bash
npm run build
```

The built files will be in the `dist` directory.

## Tech Stack

- React 18
- TypeScript
- Vite
- Tailwind CSS
- Recharts
- Axios
- Lucide React (icons)
