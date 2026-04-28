import { useEffect, useState } from 'react';
import { Database, Info, RefreshCw } from 'lucide-react';
import {
  type DatabaseInstanceDetails,
  metricsApi,
} from '../services/api';

export const AzureDatabasesPage = () => {
  const [instances, setInstances] = useState<DatabaseInstanceDetails[]>([]);
  const [selected, setSelected] = useState<DatabaseInstanceDetails | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [lastUpdated, setLastUpdated] = useState<Date | null>(null);

  const fetchInstances = async () => {
    try {
      setLoading(true);
      setError(null);
      const response = await metricsApi.getAzureDatabaseInstanceDetails();
      setInstances(response.instances);
      if (!selected && response.instances.length > 0) {
        setSelected(response.instances[0]);
      }
      setLastUpdated(new Date(response.timestamp));
    } catch (err) {
      console.error('Error fetching Azure database instances', err);
      setError('Failed to load Azure database instances.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchInstances();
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
            <Database className="w-6 h-6 text-white" />
          </div>
          <div>
            <h2 className="text-2xl font-bold text-gray-900 dark:text-white">
              Azure Database Instances
            </h2>
            <p className="text-sm text-gray-500 dark:text-gray-400">
              Demo view of Azure SQL instances (synthetic data for now).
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
                    Tier
                  </th>
                </tr>
              </thead>
              <tbody className="bg-white dark:bg-gray-800 divide-y divide-gray-200 dark:divide-gray-700">
                {instances.map((db) => {
                  const isSelected = selected?.id === db.id;
                  return (
                    <tr
                      key={db.id}
                      onClick={() => setSelected(db)}
                      className={`cursor-pointer hover:bg-gray-50 dark:hover:bg-gray-700/60 ${
                        isSelected ? 'bg-primary-50 dark:bg-primary-900/20' : ''
                      }`}
                    >
                      <td className="px-4 py-3 text-sm text-gray-900 dark:text-white">
                        {db.name}
                      </td>
                      <td className="px-4 py-3 text-sm text-gray-500 dark:text-gray-300">
                        {db.region}
                      </td>
                      <td className="px-4 py-3 text-sm text-gray-500 dark:text-gray-300">
                        {db.tier}
                      </td>
                    </tr>
                  );
                })}
                {instances.length === 0 && (
                  <tr>
                    <td
                      colSpan={3}
                      className="px-4 py-6 text-center text-sm text-gray-500 dark:text-gray-400"
                    >
                      No Azure DB instances available yet.
                    </td>
                  </tr>
                )}
              </tbody>
            </table>
          </div>
        </div>

        <div className="bg-white dark:bg-gray-800 rounded-xl shadow-sm border border-gray-200 dark:border-gray-700 p-6">
          {selected ? (
            <div className="space-y-6">
              <div className="flex items-center justify-between">
                <div>
                  <h3 className="text-xl font-semibold text-gray-900 dark:text-white">
                    {selected.name}
                  </h3>
                  <p className="text-sm text-gray-500 dark:text-gray-400">
                    {selected.region} • {selected.engine}
                  </p>
                  <p className="text-xs text-gray-500 dark:text-gray-400 mt-1">
                    Tier: {selected.tier}
                  </p>
                </div>
              </div>

              <div>
                <h4 className="text-sm font-semibold text-gray-900 dark:text-white mb-2">
                  Connection
                </h4>
                <p className="text-sm text-gray-900 dark:text-white break-all">
                  {selected.connectionName || (
                    <span className="text-gray-400">N/A</span>
                  )}
                </p>
              </div>

              <div>
                <h4 className="text-sm font-semibold text-gray-900 dark:text-white mb-2">
                  Labels
                </h4>
                {Object.keys(selected.labels || {}).length === 0 ? (
                  <p className="text-sm text-gray-500 dark:text-gray-400">
                    No labels set on this instance.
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
              Select an Azure DB instance from the list to see details.
            </div>
          )}
        </div>
      </div>
    </div>
  );
};

