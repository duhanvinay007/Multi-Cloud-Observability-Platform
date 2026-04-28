import { useEffect, useState } from 'react';
import { Cloud, Info, RefreshCw, Server } from 'lucide-react';
import {
  type AzureInstanceDetails,
  metricsApi,
} from '../services/api';

export const AzureInstancesPage = () => {
  const [instances, setInstances] = useState<AzureInstanceDetails[]>([]);
  const [selected, setSelected] = useState<AzureInstanceDetails | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [lastUpdated, setLastUpdated] = useState<Date | null>(null);

  const fetchInstances = async () => {
    try {
      setLoading(true);
      setError(null);
      const response = await metricsApi.getAzureInstanceDetails();
      setInstances(response.instances);
      if (!selected && response.instances.length > 0) {
        setSelected(response.instances[0]);
      }
      setLastUpdated(new Date(response.timestamp));
    } catch (err) {
      console.error('Error fetching Azure instances', err);
      setError(
        'Failed to load Azure instance details. Ensure Azure is enabled and credentials are valid.',
      );
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchInstances();
  }, []);

  const powerStateColor = (state: string) => {
    const normalized = state.toLowerCase();
    if (normalized.includes('running')) {
      return 'bg-green-100 text-green-800 dark:bg-green-900/30 dark:text-green-300';
    }
    if (normalized.includes('deallocated') || normalized.includes('stopped')) {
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
            <Cloud className="w-6 h-6 text-white" />
          </div>
          <div>
            <h2 className="text-2xl font-bold text-gray-900 dark:text-white">
              Azure Virtual Machines
            </h2>
            <p className="text-sm text-gray-500 dark:text-gray-400">
              Region-wise VM details with power state and networking.
            </p>
            {lastUpdated && (
              <p className="text-xs text-gray-500 dark:text-gray-400 mt-1">
                Last updated: {lastUpdated.toLocaleString()}
              </p>
            )}
          </div>
        </div>
        <button
          onClick={fetchInstances}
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
        {/* Instances list */}
        <div className="bg-white dark:bg-gray-800 rounded-xl shadow-sm border border-gray-200 dark:border-gray-700 overflow-hidden">
          <div className="border-b border-gray-200 dark:border-gray-700 px-4 py-3 flex items-center justify-between">
            <h3 className="text-sm font-semibold text-gray-900 dark:text-white">
              Instances ({instances.length})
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
                    Region
                  </th>
                  <th className="px-4 py-2 text-left text-xs font-medium text-gray-500 dark:text-gray-400 uppercase tracking-wider">
                    Size
                  </th>
                  <th className="px-4 py-2 text-left text-xs font-medium text-gray-500 dark:text-gray-400 uppercase tracking-wider">
                    State
                  </th>
                </tr>
              </thead>
              <tbody className="bg-white dark:bg-gray-800 divide-y divide-gray-200 dark:divide-gray-700">
                {instances.map((vm) => {
                  const isSelected = selected?.id === vm.id;
                  return (
                    <tr
                      key={vm.id}
                      onClick={() => setSelected(vm)}
                      className={`cursor-pointer hover:bg-gray-50 dark:hover:bg-gray-700/60 ${
                        isSelected ? 'bg-primary-50 dark:bg-primary-900/20' : ''
                      }`}
                    >
                      <td className="px-4 py-3 text-sm text-gray-900 dark:text-white">
                        <div className="flex items-center gap-2">
                          <Server className="w-4 h-4 text-gray-400" />
                          <span className="font-medium">{vm.name}</span>
                        </div>
                      </td>
                      <td className="px-4 py-3 text-sm text-gray-500 dark:text-gray-300">
                        {vm.region}
                      </td>
                      <td className="px-4 py-3 text-sm text-gray-500 dark:text-gray-300">
                        {vm.size}
                      </td>
                      <td className="px-4 py-3 text-sm">
                        <span
                          className={`inline-flex items-center px-2 py-0.5 rounded-full text-xs font-medium ${powerStateColor(
                            vm.powerState,
                          )}`}
                        >
                          {vm.powerState}
                        </span>
                      </td>
                    </tr>
                  );
                })}
                {instances.length === 0 && (
                  <tr>
                    <td
                      colSpan={4}
                      className="px-4 py-6 text-center text-sm text-gray-500 dark:text-gray-400"
                    >
                      No Azure VMs found or Azure metrics are disabled.
                    </td>
                  </tr>
                )}
              </tbody>
            </table>
          </div>
        </div>

        {/* Details */}
        <div className="bg-white dark:bg-gray-800 rounded-xl shadow-sm border border-gray-200 dark:border-gray-700 p-6">
          {selected ? (
            <div className="space-y-6">
              <div className="flex items-center justify-between">
                <div>
                  <h3 className="text-xl font-semibold text-gray-900 dark:text-white">
                    {selected.name}
                  </h3>
                  <p className="text-sm text-gray-500 dark:text-gray-400">
                    {selected.region} • {selected.resourceGroup}
                  </p>
                  <p className="text-xs text-gray-500 dark:text-gray-400 mt-1">
                    Size: {selected.size}
                  </p>
                </div>
                <span
                  className={`inline-flex items-center px-3 py-1 rounded-full text-xs font-medium ${powerStateColor(
                    selected.powerState,
                  )}`}
                >
                  {selected.powerState}
                </span>
              </div>

              <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
                <div className="bg-gray-50 dark:bg-gray-900/40 rounded-lg p-4">
                  <p className="text-xs font-medium text-gray-500 dark:text-gray-400 mb-1">
                    IP Addresses
                  </p>
                  <p className="text-sm text-gray-900 dark:text-white">
                    Private:{' '}
                    {selected.privateIp || (
                      <span className="text-gray-400">N/A</span>
                    )}
                  </p>
                  <p className="text-sm text-gray-900 dark:text-white">
                    Public:{' '}
                    {selected.publicIp || (
                      <span className="text-gray-400">N/A</span>
                    )}
                  </p>
                </div>
                <div className="bg-gray-50 dark:bg-gray-900/40 rounded-lg p-4">
                  <p className="text-xs font-medium text-gray-500 dark:text-gray-400 mb-1">
                    Attached disks
                  </p>
                  <p className="text-sm text-gray-900 dark:text-white">
                    {selected.diskIds.length} disk
                    {selected.diskIds.length === 1 ? '' : 's'}
                  </p>
                </div>
              </div>

              <div>
                <h4 className="text-sm font-semibold text-gray-900 dark:text-white mb-2">
                  Disk IDs
                </h4>
                {selected.diskIds.length === 0 ? (
                  <p className="text-sm text-gray-500 dark:text-gray-400">
                    No disks reported for this VM.
                  </p>
                ) : (
                  <ul className="space-y-1 max-h-36 overflow-auto text-xs">
                    {selected.diskIds.map((id) => (
                      <li key={id} className="text-gray-900 dark:text-gray-100 break-all">
                        {id}
                      </li>
                    ))}
                  </ul>
                )}
              </div>

              <div>
                <h4 className="text-sm font-semibold text-gray-900 dark:text-white mb-2">
                  Tags
                </h4>
                {Object.keys(selected.tags || {}).length === 0 ? (
                  <p className="text-sm text-gray-500 dark:text-gray-400">
                    No tags set on this VM.
                  </p>
                ) : (
                  <div className="flex flex-wrap gap-2">
                    {Object.entries(selected.tags).map(([key, value]) => (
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
              Select an Azure VM from the list to see details.
            </div>
          )}
        </div>
      </div>
    </div>
  );
};
