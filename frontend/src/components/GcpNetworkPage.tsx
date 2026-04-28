import { useEffect, useState } from 'react';
import { Network, Info, RefreshCw } from 'lucide-react';
import {
  type GcpNetworkDetails,
  metricsApi,
} from '../services/api';

export const GcpNetworkPage = () => {
  const [networks, setNetworks] = useState<GcpNetworkDetails[]>([]);
  const [selected, setSelected] = useState<GcpNetworkDetails | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [lastUpdated, setLastUpdated] = useState<Date | null>(null);

  const fetchNetworks = async () => {
    try {
      setLoading(true);
      setError(null);
      const response = await metricsApi.getGcpNetworkDetails();
      setNetworks(response.networks);
      if (!selected && response.networks.length > 0) {
        setSelected(response.networks[0]);
      }
      setLastUpdated(new Date(response.timestamp));
    } catch (err) {
      console.error('Error fetching network details', err);
      setError('Failed to load network details. Please verify the backend is running.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchNetworks();
  }, []);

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
            <Network className="w-6 h-6 text-white" />
          </div>
          <div>
            <h2 className="text-2xl font-bold text-gray-900 dark:text-white">
              GCP VPC Networks
            </h2>
            <p className="text-sm text-gray-500 dark:text-gray-400">
              Detailed view of VPCs, subnetworks and labels.
            </p>
            {lastUpdated && (
              <p className="text-xs text-gray-500 dark:text-gray-400 mt-1">
                Last updated: {lastUpdated.toLocaleString()}
              </p>
            )}
          </div>
        </div>
        <button
          onClick={fetchNetworks}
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
        {/* Networks list */}
        <div className="bg-white dark:bg-gray-800 rounded-xl shadow-sm border border-gray-200 dark:border-gray-700 overflow-hidden">
          <div className="border-b border-gray-200 dark:border-gray-700 px-4 py-3 flex items-center justify-between">
            <h3 className="text-sm font-semibold text-gray-900 dark:text-white">
              Networks ({networks.length})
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
                    Project
                  </th>
                  <th className="px-4 py-2 text-left text-xs font-medium text-gray-500 dark:text-gray-400 uppercase tracking-wider">
                    Subnetworks
                  </th>
                </tr>
              </thead>
              <tbody className="bg-white dark:bg-gray-800 divide-y divide-gray-200 dark:divide-gray-700">
                {networks.map((network) => {
                  const isSelected = selected?.id === network.id;
                  return (
                    <tr
                      key={network.id}
                      onClick={() => setSelected(network)}
                      className={`cursor-pointer hover:bg-gray-50 dark:hover:bg-gray-700/60 ${
                        isSelected ? 'bg-primary-50 dark:bg-primary-900/20' : ''
                      }`}
                    >
                      <td className="px-4 py-3 text-sm text-gray-900 dark:text-white">
                        {network.name}
                      </td>
                      <td className="px-4 py-3 text-sm text-gray-500 dark:text-gray-300">
                        {network.projectId}
                      </td>
                      <td className="px-4 py-3 text-sm text-gray-500 dark:text-gray-300">
                        {network.subnetworks.length}
                      </td>
                    </tr>
                  );
                })}
                {networks.length === 0 && (
                  <tr>
                    <td
                      colSpan={3}
                      className="px-4 py-6 text-center text-sm text-gray-500 dark:text-gray-400"
                    >
                      No networks found in this project.
                    </td>
                  </tr>
                )}
              </tbody>
            </table>
          </div>
        </div>

        {/* Network details */}
        <div className="bg-white dark:bg-gray-800 rounded-xl shadow-sm border border-gray-200 dark:border-gray-700 p-6">
          {selected ? (
            <div className="space-y-6">
              <div>
                <h3 className="text-xl font-semibold text-gray-900 dark:text-white">
                  {selected.name}
                </h3>
                {selected.description && (
                  <p className="text-sm text-gray-500 dark:text-gray-400 mt-1">
                    {selected.description}
                  </p>
                )}
                <p className="text-xs text-gray-500 dark:text-gray-400 mt-2">
                  Project: {selected.projectId}
                </p>
              </div>

              <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
                <div className="bg-gray-50 dark:bg-gray-900/40 rounded-lg p-4">
                  <p className="text-xs font-medium text-gray-500 dark:text-gray-400 mb-1">
                    Auto create subnetworks
                  </p>
                  <p className="text-sm text-gray-900 dark:text-white">
                    {selected.autoCreateSubnetworks ? 'Enabled' : 'Disabled'}
                  </p>
                </div>
                <div className="bg-gray-50 dark:bg-gray-900/40 rounded-lg p-4">
                  <p className="text-xs font-medium text-gray-500 dark:text-gray-400 mb-1">
                    Subnetworks count
                  </p>
                  <p className="text-sm text-gray-900 dark:text-white">
                    {selected.subnetworks.length}
                  </p>
                </div>
              </div>

              <div>
                <h4 className="text-sm font-semibold text-gray-900 dark:text-white mb-2">
                  Subnetworks
                </h4>
                {selected.subnetworks.length === 0 ? (
                  <p className="text-sm text-gray-500 dark:text-gray-400">
                    No subnetworks attached to this VPC.
                  </p>
                ) : (
                  <ul className="space-y-1 max-h-40 overflow-auto text-xs">
                    {selected.subnetworks.map((sub) => (
                      <li
                        key={sub}
                        className="text-gray-900 dark:text-gray-100 break-all"
                      >
                        {sub}
                      </li>
                    ))}
                  </ul>
                )}
              </div>

              <div>
                <h4 className="text-sm font-semibold text-gray-900 dark:text-white mb-2">
                  Labels
                </h4>
                {Object.keys(selected.labels || {}).length === 0 ? (
                  <p className="text-sm text-gray-500 dark:text-gray-400">
                    No labels set on this network.
                  </p>
                ) : (
                  <div className="flex flex-wrap gap-2">
                    {Object.entries(selected.labels).map(([key, value]) => (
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
              Select a network from the list to see details.
            </div>
          )}
        </div>
      </div>
    </div>
  );
};

