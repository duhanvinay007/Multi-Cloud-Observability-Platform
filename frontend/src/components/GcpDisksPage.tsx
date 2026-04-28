import { useEffect, useState } from 'react';
import { HardDrive, Info, RefreshCw } from 'lucide-react';
import {
  type GcpDiskDetails,
  metricsApi,
} from '../services/api';

export const GcpDisksPage = () => {
  const [disks, setDisks] = useState<GcpDiskDetails[]>([]);
  const [selectedDisk, setSelectedDisk] = useState<GcpDiskDetails | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [lastUpdated, setLastUpdated] = useState<Date | null>(null);

  const fetchDisks = async () => {
    try {
      setLoading(true);
      setError(null);
      const response = await metricsApi.getGcpDiskDetails();
      setDisks(response.disks);
      if (!selectedDisk && response.disks.length > 0) {
        setSelectedDisk(response.disks[0]);
      }
      setLastUpdated(new Date(response.timestamp));
    } catch (err) {
      console.error('Error fetching disk details', err);
      setError('Failed to load disk details. Please verify the backend is running.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchDisks();
  }, []);

  const statusColor = (status: string) => {
    if (status.toUpperCase() === 'READY') {
      return 'bg-green-100 text-green-800 dark:bg-green-900/30 dark:text-green-300';
    }
    if (status.toUpperCase() === 'CREATING' || status.toUpperCase() === 'RESTORING') {
      return 'bg-yellow-100 text-yellow-800 dark:bg-yellow-900/30 dark:text-yellow-300';
    }
    if (status.toUpperCase() === 'FAILED' || status.toUpperCase() === 'DELETING') {
      return 'bg-red-100 text-red-800 dark:bg-red-900/30 dark:text-red-300';
    }
    return 'bg-gray-100 text-gray-800 dark:bg-gray-700 dark:text-gray-200';
  };

  if (loading && !lastUpdated) {
    return (
      <div className="flex items-center justify-center h-64">
        <RefreshCw className="w-8 h-8 animate-spin text-primary-600" />
      </div>
    );
  }

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between">
        <div className="flex items-center gap-3">
          <div className="p-2 bg-primary-600 rounded-lg">
            <HardDrive className="w-6 h-6 text-white" />
          </div>
          <div>
            <h2 className="text-2xl font-bold text-gray-900 dark:text-white">
              GCP Disks
            </h2>
            <p className="text-sm text-gray-500 dark:text-gray-400">
              Detailed information about all persistent disks in the project.
            </p>
            {lastUpdated && (
              <p className="text-xs text-gray-500 dark:text-gray-400 mt-1">
                Last updated: {lastUpdated.toLocaleString()}
              </p>
            )}
          </div>
        </div>
        <button
          onClick={fetchDisks}
          disabled={loading}
          className="flex items-center gap-2 px-4 py-2 bg-primary-600 text-white rounded-lg hover:bg-primary-700 disabled:opacity-50 disabled:cursor-not-allowed transition-colors"
        >
          <RefreshCw className={`w-4 h-4 ${loading ? 'animate-spin' : ''}`} />
          Refresh
        </button>
      </div>

      {error && (
        <div className="bg-red-50 dark:bg-red-900/20 border border-red-200 dark:border-red-800 rounded-lg p-4 flex items-start gap-3">
          <Info className="w-5 h-5 text-red-600 dark:text-red-300 mt-0.5" />
          <p className="text-sm text-red-800 dark:text-red-200">{error}</p>
        </div>
      )}

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        {/* Disks list */}
        <div className="bg-white dark:bg-gray-800 rounded-xl shadow-sm border border-gray-200 dark:border-gray-700 overflow-hidden">
          <div className="border-b border-gray-200 dark:border-gray-700 px-4 py-3 flex items-center justify-between">
            <h3 className="text-sm font-semibold text-gray-900 dark:text-white">
              Disks ({disks.length})
            </h3>
          </div>
          <div className="max-h-[520px] overflow-auto">
            <table className="min-w-full divide-y divide-gray-200 dark:divide-gray-700">
              <thead className="bg-gray-50 dark:bg-gray-900/40">
                <tr>
                  <th className="px-4 py-2 text-left text-xs font-medium text-gray-500 dark:text-gray-400 uppercase tracking-wider">
                    Name
                  </th>
                  <th className="px-4 py-2 text-left text-xs font-medium text-gray-500 dark:text-gray-400 uppercase tracking-wider">
                    Zone
                  </th>
                  <th className="px-4 py-2 text-left text-xs font-medium text-gray-500 dark:text-gray-400 uppercase tracking-wider">
                    Type
                  </th>
                  <th className="px-4 py-2 text-right text-xs font-medium text-gray-500 dark:text-gray-400 uppercase tracking-wider">
                    Size (GB)
                  </th>
                </tr>
              </thead>
              <tbody className="bg-white dark:bg-gray-800 divide-y divide-gray-200 dark:divide-gray-700">
                {disks.map((disk) => {
                  const isSelected = selectedDisk?.id === disk.id;
                  return (
                    <tr
                      key={disk.id}
                      onClick={() => setSelectedDisk(disk)}
                      className={`cursor-pointer hover:bg-gray-50 dark:hover:bg-gray-700/60 ${
                        isSelected ? 'bg-primary-50 dark:bg-primary-900/20' : ''
                      }`}
                    >
                      <td className="px-4 py-3 text-sm text-gray-900 dark:text-white">
                        {disk.name}
                      </td>
                      <td className="px-4 py-3 text-sm text-gray-500 dark:text-gray-300">
                        {disk.zone}
                      </td>
                      <td className="px-4 py-3 text-sm text-gray-500 dark:text-gray-300">
                        {disk.type}
                      </td>
                      <td className="px-4 py-3 text-sm text-gray-900 dark:text-white text-right">
                        {disk.sizeGb}
                      </td>
                    </tr>
                  );
                })}
                {disks.length === 0 && (
                  <tr>
                    <td
                      colSpan={4}
                      className="px-4 py-6 text-center text-sm text-gray-500 dark:text-gray-400"
                    >
                      No disks found in this project.
                    </td>
                  </tr>
                )}
              </tbody>
            </table>
          </div>
        </div>

        {/* Disk details */}
        <div className="bg-white dark:bg-gray-800 rounded-xl shadow-sm border border-gray-200 dark:border-gray-700 p-6">
          {selectedDisk ? (
            <div className="space-y-6">
              <div className="flex items-center justify-between">
                <div>
                  <h3 className="text-xl font-semibold text-gray-900 dark:text-white">
                    {selectedDisk.name}
                  </h3>
                  <p className="text-sm text-gray-500 dark:text-gray-400">
                    {selectedDisk.zone} • {selectedDisk.type}
                  </p>
                </div>
                <span
                  className={`inline-flex items-center px-3 py-1 rounded-full text-xs font-medium ${statusColor(
                    selectedDisk.status,
                  )}`}
                >
                  {selectedDisk.status}
                </span>
              </div>

              <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
                <div className="bg-gray-50 dark:bg-gray-900/40 rounded-lg p-4">
                  <p className="text-xs font-medium text-gray-500 dark:text-gray-400 mb-1">
                    Capacity
                  </p>
                  <p className="text-sm text-gray-900 dark:text-white">
                    {selectedDisk.sizeGb} GB
                  </p>
                </div>
              </div>

              {/* Users / attached instances */}
              <div>
                <h4 className="text-sm font-semibold text-gray-900 dark:text-white mb-2">
                  Attached To
                </h4>
                {selectedDisk.users.length === 0 ? (
                  <p className="text-sm text-gray-500 dark:text-gray-400">
                    This disk is not currently attached to any instances.
                  </p>
                ) : (
                  <ul className="space-y-1">
                    {selectedDisk.users.map((user) => (
                      <li
                        key={user}
                        className="text-sm text-gray-900 dark:text-gray-100 break-all"
                      >
                        {user}
                      </li>
                    ))}
                  </ul>
                )}
              </div>

              {/* Labels */}
              <div>
                <h4 className="text-sm font-semibold text-gray-900 dark:text-white mb-2">
                  Labels
                </h4>
                {Object.keys(selectedDisk.labels || {}).length === 0 ? (
                  <p className="text-sm text-gray-500 dark:text-gray-400">
                    No labels set on this disk.
                  </p>
                ) : (
                  <div className="flex flex-wrap gap-2">
                    {Object.entries(selectedDisk.labels).map(([key, value]) => (
                      <span
                        key={key}
                        className="inline-flex items-center px-2.5 py-1 rounded-full text-xs bg-gray-100 text-gray-800 dark:bg-gray-900/60 dark:text-gray-200 border border-gray-200 dark:border-gray-700"
                      >
                        <span className="font-medium mr-1">{key}:</span>
                        {value}
                      </span>
                    ))}
                  </div>
                )}
              </div>
            </div>
          ) : (
            <div className="h-full flex items-center justify-center text-sm text-gray-500 dark:text-gray-400">
              Select a disk from the list to see details.
            </div>
          )}
        </div>
      </div>
    </div>
  );
};
