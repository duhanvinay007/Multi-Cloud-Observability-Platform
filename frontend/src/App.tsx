import { Cloud, Database, Activity, Server, Wallet, BarChart3 } from 'lucide-react';
import { BrowserRouter, Routes, Route, NavLink, Navigate } from 'react-router-dom';
import { GcpSection } from './components/GcpSection';
import { AzureSection } from './components/AzureSection';
import { AwsPlaceholderPage } from './components/AwsPlaceholderPage';
import { CostDashboard } from './components/CostDashboard';
import { MultiCloudCostAnalysis } from './components/MultiCloudCostAnalysis';

function App() {
  return (
    <BrowserRouter>
      <div className="min-h-screen bg-gradient-to-br from-gray-50 to-gray-100 dark:from-gray-900 dark:to-gray-800">
        {/* Header */}
        <header className="bg-white dark:bg-gray-800 shadow-sm border-b border-gray-200 dark:border-gray-700">
          <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-6">
            <div className="flex items-center justify-between">
              <div className="flex items-center gap-3">
                <div className="p-2 bg-primary-600 rounded-lg">
                  <Activity className="w-6 h-6 text-white" />
                </div>
                <div>
                  <h1 className="text-2xl font-bold text-gray-900 dark:text-white">
                    Cloud Metrics Dashboard
                  </h1>
                  <p className="text-sm text-gray-500 dark:text-gray-400">
                    Real-time monitoring for GCP and Azure
                  </p>
                </div>
              </div>
            </div>
          </div>
        </header>

        {/* Provider Navigation */}
        <div className="bg-white/60 dark:bg-gray-900/60 border-b border-gray-200 dark:border-gray-800">
          <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8">
            <nav className="flex gap-4">
              <NavLink
                to="/gcp/overview"
                className={({ isActive }) =>
                  `flex items-center gap-2 px-4 py-3 text-sm font-medium border-b-2 transition-colors ${
                    isActive
                      ? 'border-primary-600 text-primary-600 dark:text-primary-400'
                      : 'border-transparent text-gray-600 dark:text-gray-400 hover:text-gray-900 dark:hover:text-gray-200'
                  }`
                }
              >
                <Cloud className="w-4 h-4" />
                GCP
              </NavLink>
              <NavLink
                to="/azure/overview"
                className={({ isActive }) =>
                  `flex items-center gap-2 px-4 py-3 text-sm font-medium border-b-2 transition-colors ${
                    isActive
                      ? 'border-primary-600 text-primary-600 dark:text-primary-400'
                      : 'border-transparent text-gray-600 dark:text-gray-400 hover:text-gray-900 dark:hover:text-gray-200'
                  }`
                }
              >
                <Database className="w-4 h-4" />
                Azure
              </NavLink>
              <NavLink
                to="/aws"
                className={({ isActive }) =>
                  `flex items-center gap-2 px-4 py-3 text-sm font-medium border-b-2 transition-colors ${
                    isActive
                      ? 'border-primary-600 text-primary-600 dark:text-primary-400'
                      : 'border-transparent text-gray-600 dark:text-gray-400 hover:text-gray-900 dark:hover:text-gray-200'
                  }`
                }
              >
                <Server className="w-4 h-4" />
                AWS
              </NavLink>
              <NavLink
                to="/costs"
                className={({ isActive }) =>
                  `flex items-center gap-2 px-4 py-3 text-sm font-medium border-b-2 transition-colors ${
                    isActive
                      ? 'border-primary-600 text-primary-600 dark:text-primary-400'
                      : 'border-transparent text-gray-600 dark:text-gray-400 hover:text-gray-900 dark:hover:text-gray-200'
                  }`
                }
              >
                <Wallet className="w-4 h-4" />
                Costs
              </NavLink>
              <NavLink
                to="/cost-analysis"
                className={({ isActive }) =>
                  `flex items-center gap-2 px-4 py-3 text-sm font-medium border-b-2 transition-colors ${
                    isActive
                      ? 'border-primary-600 text-primary-600 dark:text-primary-400'
                      : 'border-transparent text-gray-600 dark:text-gray-400 hover:text-gray-900 dark:hover:text-gray-200'
                  }`
                }
              >
                <BarChart3 className="w-4 h-4" />
                Cost Analysis
              </NavLink>
            </nav>
          </div>
        </div>

        {/* Page Content */}
        <main className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-6">
          <Routes>
            <Route path="/" element={<Navigate to="/gcp/overview" replace />} />
            <Route path="/gcp/*" element={<GcpSection />} />
            <Route path="/azure/*" element={<AzureSection />} />
            <Route path="/aws" element={<AwsPlaceholderPage />} />
            <Route path="/costs" element={<CostDashboard />} />
            <Route path="/cost-analysis" element={<MultiCloudCostAnalysis />} />
          </Routes>
        </main>

        {/* Footer */}
        <footer className="mt-12 border-t border-gray-200 dark:border-gray-700 bg-white dark:bg-gray-800">
          <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-6">
            <p className="text-center text-sm text-gray-500 dark:text-gray-400">
              Cloud Metrics Dashboard © 2025
            </p>
          </div>
        </footer>
      </div>
    </BrowserRouter>
  );
}

export default App;
