import { useEffect, useState } from 'react';
import {
  Server,
  HardDrive,
  Loader,
  Network,
  Database,
  RefreshCw,
  Cloud,
} from 'lucide-react';
import { MetricCard } from './MetricCard';
import { ResourceSection } from './ResourceSection';
import { metricsApi } from '../services/api';
import type { CloudMetric } from '../services/api';
import { useNavigate } from 'react-router-dom';

export const ComprehensiveDashboard = ({ cloudProvider }: { cloudProvider: 'gcp' | 'azure' }) => {
  const [allMetrics, setAllMetrics] = useState<CloudMetric[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [lastUpdated, setLastUpdated] = useState<Date | null>(null);

  const fetchAllMetrics = async () => {
    try {
      setLoading(true);
      setError(null);
      
      const apiCalls = cloudProvider === 'gcp' 
        ? [
            metricsApi.getGcpComputeMetrics(),
            metricsApi.getGcpStorageMetrics(),
            metricsApi.getGcpLoadBalancerMetrics(),
            metricsApi.getGcpNetworkMetrics(),
            metricsApi.getGcpStorageBucketMetrics(),
            metricsApi.getGcpDatabaseMetrics(),
          ]
        : [
            metricsApi.getAzureComputeMetrics(),
            metricsApi.getAzureStorageMetrics(),
            metricsApi.getAzureLoadBalancerMetrics(),
            metricsApi.getAzureNetworkMetrics(),
            metricsApi.getAzureDatabaseMetrics(),
          ];

      const results = await Promise.allSettled(apiCalls);

      const allMetricsList: CloudMetric[] = [];
      
      results.forEach((result) => {
        if (result.status === 'fulfilled') {
          allMetricsList.push(...result.value.metrics);
        }
      });

      setAllMetrics(allMetricsList);
      setLastUpdated(new Date());
    } catch (err) {
      setError('Failed to fetch metrics. Make sure the backend is running.');
      console.error('Error fetching metrics:', err);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchAllMetrics();
    const interval = setInterval(fetchAllMetrics, 30000);
    return () => clearInterval(interval);
  }, [cloudProvider]);

  const getMetricsByType = (type: string) => {
    return allMetrics.filter((m) => m.metricType.includes(type));
  };

  const calculateComputeStats = () => {
    const computeMetrics = getMetricsByType('compute');
    let total = 0, running = 0, stopped = 0;
    
    computeMetrics.forEach((m) => {
      if (m.metricType.includes('total')) total += m.value;
      if (m.metricType.includes('running')) running += m.value;
      if (m.metricType.includes('stopped')) stopped += m.value;
    });
    
    return { total, running, stopped };
  };

  const computeStats = calculateComputeStats();
  const navigate = useNavigate();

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
          <Cloud className="w-8 h-8 text-primary-600" />
          <div>
            <h2 className="text-2xl font-bold text-gray-900 dark:text-white">
              {cloudProvider.toUpperCase()} Cloud Resources
            </h2>
            {lastUpdated && (
              <p className="text-sm text-gray-500 dark:text-gray-400">
                Last updated: {lastUpdated.toLocaleTimeString()}
              </p>
            )}
          </div>
        </div>
        <button
          onClick={fetchAllMetrics}
          disabled={loading}
          className="flex items-center gap-2 px-4 py-2 bg-primary-600 text-white rounded-lg hover:bg-primary-700 disabled:opacity-50 disabled:cursor-not-allowed transition-colors"
        >
          <RefreshCw className={`w-4 h-4 ${loading ? 'animate-spin' : ''}`} />
          Refresh
        </button>
      </div>

      {error && (
        <div className="bg-red-50 dark:bg-red-900/20 border border-red-200 dark:border-red-800 rounded-lg p-4">
          <p className="text-red-800 dark:text-red-200">{error}</p>
        </div>
      )}

      {/* Compute Section */}
      <div>
        <h3 className="text-xl font-semibold text-gray-900 dark:text-white mb-4">Compute Resources</h3>
        <div className="grid grid-cols-1 md:grid-cols-3 gap-6">
          <MetricCard
            title="Total Instances"
            value={computeStats.total}
            icon={Server}
            color="blue"
            onClick={cloudProvider === 'gcp' ? () => navigate('/gcp/instances') : undefined}
          />
          <MetricCard
            title="Running Instances"
            value={computeStats.running}
            icon={Server}
            color="green"
          />
          <MetricCard
            title="Stopped Instances"
            value={computeStats.stopped}
            icon={Server}
            color="orange"
          />
        </div>
      </div>

      {/* Storage Section */}
      <div>
        <h3 className="text-xl font-semibold text-gray-900 dark:text-white mb-4">Storage Resources</h3>
        <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
          <ResourceSection
            title="Disks"
            icon={HardDrive}
            metrics={getMetricsByType('disk')}
            color="purple"
          />
          <ResourceSection
            title="Storage Buckets"
            icon={HardDrive}
            metrics={getMetricsByType('storage_bucket')}
            color="blue"
          />
        </div>
      </div>

      {/* Networking Section */}
      <div>
        <h3 className="text-xl font-semibold text-gray-900 dark:text-white mb-4">Networking</h3>
        <ResourceSection
          title="VPCs & Subnets"
          icon={Network}
          metrics={getMetricsByType('network')}
          color="green"
        />
      </div>

      {/* Load Balancers */}
      <div>
        <h3 className="text-xl font-semibold text-gray-900 dark:text-white mb-4">Load Balancers</h3>
        <ResourceSection
          title="Load Balancers"
          icon={Loader}
          metrics={getMetricsByType('loadbalancer')}
          color="orange"
        />
      </div>

      {/* Databases */}
      <div>
        <h3 className="text-xl font-semibold text-gray-900 dark:text-white mb-4">Databases</h3>
        <ResourceSection
          title="Database Instances"
          icon={Database}
          metrics={getMetricsByType('database')}
          color="purple"
        />
      </div>
    </div>
  );
};
