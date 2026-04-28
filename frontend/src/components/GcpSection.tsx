import { NavLink, Routes, Route, Navigate } from 'react-router-dom';
import { Cloud, HardDrive, Network, Database } from 'lucide-react';
import { ComprehensiveDashboard } from './ComprehensiveDashboard';
import { GcpInstancesPage } from './GcpInstancesPage';
import { GcpDisksPage } from './GcpDisksPage';
import { GcpNetworkPage } from './GcpNetworkPage';
import { GcpDatabasesPage } from './GcpDatabasesPage';

export const GcpSection = () => {
  return (
    <div className="space-y-4">
      <div className="bg-white/60 dark:bg-gray-900/60 border border-gray-200 dark:border-gray-800 rounded-xl px-4 sm:px-6 lg:px-8 py-3">
        <div className="flex items-center gap-3">
          <div className="p-2 bg-primary-600 rounded-lg">
            <Cloud className="w-5 h-5 text-white" />
          </div>
          <div>
            <h2 className="text-lg font-semibold text-gray-900 dark:text-white">
              Google Cloud Platform
            </h2>
            <p className="text-xs text-gray-500 dark:text-gray-400">
              Instances, storage, and networking metrics for GCP.
            </p>
          </div>
        </div>

        <nav className="mt-4 flex flex-wrap gap-2">
          <NavLink
            to="/gcp/overview"
            className={({ isActive }) =>
              `flex items-center gap-2 px-3 py-1.5 text-xs sm:text-sm font-medium rounded-md border ${
                isActive
                  ? 'border-primary-600 bg-primary-50 text-primary-700 dark:bg-primary-900/30 dark:text-primary-300'
                  : 'border-transparent text-gray-600 dark:text-gray-400 hover:text-gray-900 dark:hover:text-gray-200 hover:bg-gray-100/60 dark:hover:bg-gray-800/60'
              }`
            }
          >
            <Cloud className="w-4 h-4" />
            Overview
          </NavLink>
          <NavLink
            to="/gcp/instances"
            className={({ isActive }) =>
              `flex items-center gap-2 px-3 py-1.5 text-xs sm:text-sm font-medium rounded-md border ${
                isActive
                  ? 'border-primary-600 bg-primary-50 text-primary-700 dark:bg-primary-900/30 dark:text-primary-300'
                  : 'border-transparent text-gray-600 dark:text-gray-400 hover:text-gray-900 dark:hover:text-gray-200 hover:bg-gray-100/60 dark:hover:bg-gray-800/60'
              }`
            }
          >
            <Cloud className="w-4 h-4" />
            Instances
          </NavLink>
          <NavLink
            to="/gcp/disks"
            className={({ isActive }) =>
              `flex items-center gap-2 px-3 py-1.5 text-xs sm:text-sm font-medium rounded-md border ${
                isActive
                  ? 'border-primary-600 bg-primary-50 text-primary-700 dark:bg-primary-900/30 dark:text-primary-300'
                  : 'border-transparent text-gray-600 dark:text-gray-400 hover:text-gray-900 dark:hover:text-gray-200 hover:bg-gray-100/60 dark:hover:bg-gray-800/60'
              }`
            }
          >
            <HardDrive className="w-4 h-4" />
            Disks
          </NavLink>
          <NavLink
            to="/gcp/network"
            className={({ isActive }) =>
              `flex items-center gap-2 px-3 py-1.5 text-xs sm:text-sm font-medium rounded-md border ${
                isActive
                  ? 'border-primary-600 bg-primary-50 text-primary-700 dark:bg-primary-900/30 dark:text-primary-300'
                  : 'border-transparent text-gray-600 dark:text-gray-400 hover:text-gray-900 dark:hover:text-gray-200 hover:bg-gray-100/60 dark:hover:bg-gray-800/60'
              }`
            }
          >
            <Network className="w-4 h-4" />
            Network
          </NavLink>
          <NavLink
            to="/gcp/databases"
            className={({ isActive }) =>
              `flex items-center gap-2 px-3 py-1.5 text-xs sm:text-sm font-medium rounded-md border ${
                isActive
                  ? 'border-primary-600 bg-primary-50 text-primary-700 dark:bg-primary-900/30 dark:text-primary-300'
                  : 'border-transparent text-gray-600 dark:text-gray-400 hover:text-gray-900 dark:hover:text-gray-200 hover:bg-gray-100/60 dark:hover:bg-gray-800/60'
              }`
            }
          >
            <Database className="w-4 h-4" />
            Databases
          </NavLink>
        </nav>
      </div>

      <Routes>
        <Route path="overview" element={<ComprehensiveDashboard cloudProvider="gcp" />} />
        <Route path="instances" element={<GcpInstancesPage />} />
        <Route path="disks" element={<GcpDisksPage />} />
        <Route path="network" element={<GcpNetworkPage />} />
        <Route path="databases" element={<GcpDatabasesPage />} />
        <Route path="*" element={<Navigate to="/gcp/overview" replace />} />
      </Routes>
    </div>
  );
};
