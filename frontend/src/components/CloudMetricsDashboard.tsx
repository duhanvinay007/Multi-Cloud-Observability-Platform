import { useEffect, useState } from 'react';
import {
  Server,
  HardDrive,
  Activity,
  TrendingUp,
  Cloud,
  RefreshCw,
} from 'lucide-react';
import { MetricCard } from './MetricCard';
import { metricsApi } from '../services/api';
import type { CloudMetric } from '../services/api';
import { MetricsChart } from './MetricsChart';

interface DashboardStats {
  totalInstances: number;
  runningInstances: number;
  stoppedInstances: number;
  totalDisks: number;
  totalStorage: number;
}

export const CloudMetricsDashboard = ({ cloudProvider }: { cloudProvider: 'gcp' | 'azure' }) => {
  const [stats, setStats] = useState<DashboardStats>({
    totalInstances: 0,
    runningInstances: 0,
    stoppedInstances: 0,
    totalDisks: 0,
    totalStorage: 0,
  });
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [lastUpdated, setLastUpdated] = useState<Date | null>(null);
  const [metrics, setMetrics] = useState<CloudMetric[]>([]);

  const fetchMetrics = async () => {
    try {
      setLoading(true);
      setError(null);
      const response =
        cloudProvider === 'gcp'
          ? await metricsApi.getGcpMetrics()
          : await metricsApi.getAzureMetrics();
      
      setMetrics(response.metrics);
      setLastUpdated(new Date());

      // Calculate stats
      const computeMetrics = response.metrics.filter((m) =>
        m.metricType.includes('compute')
      );
      const storageMetrics = response.metrics.filter((m) =>
        m.metricType.includes('disk')
      );

      let totalInstances = 0;
      let runningInstances = 0;
      let stoppedInstances = 0;
      let totalDisks = 0;
      let totalStorage = 0;

      computeMetrics.forEach((metric) => {
        if (metric.metricType.includes('total')) {
          totalInstances += metric.value;
        } else if (metric.metricType.includes('running')) {
          runningInstances += metric.value;
        } else if (metric.metricType.includes('stopped')) {
          stoppedInstances += metric.value;
        }
      });

      storageMetrics.forEach((metric) => {
        if (metric.metricType.includes('count')) {
          totalDisks += metric.value;
        } else if (metric.metricType.includes('usage')) {
          totalStorage += metric.value;
        }
      });

      setStats({
        totalInstances,
        runningInstances,
        stoppedInstances,
        totalDisks,
        totalStorage,
      });
    } catch (err) {
      setError('Failed to fetch metrics. Make sure the backend is running.');
      console.error('Error fetching metrics:', err);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchMetrics();
    const interval = setInterval(fetchMetrics, 30000); // Refresh every 30 seconds
    return () => clearInterval(interval);
  }, [cloudProvider]);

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
              {cloudProvider.toUpperCase()} Cloud Metrics
            </h2>
            {lastUpdated && (
              <p className="text-sm text-gray-500 dark:text-gray-400">
                Last updated: {lastUpdated.toLocaleTimeString()}
              </p>
            )}
          </div>
        </div>
        <button
          onClick={fetchMetrics}
          disabled={loading}
          className="flex items-center gap-2 px-4 py-2 bg-primary-600 text-white rounded-lg hover:bg-primary-700 disabled:opacity-50 disabled:cursor-not-allowed transition-colors"
        >
          <RefreshCw
            className={`w-4 h-4 ${loading ? 'animate-spin' : ''}`}
          />
          Refresh
        </button>
      </div>

      {error && (
        <div className="bg-red-50 dark:bg-red-900/20 border border-red-200 dark:border-red-800 rounded-lg p-4">
          <p className="text-red-800 dark:text-red-200">{error}</p>
        </div>
      )}

      <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-6">
        <MetricCard
          title="Total Instances"
          value={stats.totalInstances}
          icon={Server}
          color="blue"
          subtitle="Across all zones/regions"
        />
        <MetricCard
          title="Running Instances"
          value={stats.runningInstances}
          icon={Activity}
          color="green"
          subtitle={`${stats.totalInstances > 0 ? Math.round((stats.runningInstances / stats.totalInstances) * 100) : 0}% of total`}
        />
        <MetricCard
          title="Stopped Instances"
          value={stats.stoppedInstances}
          icon={TrendingUp}
          color="orange"
          subtitle={`${stats.totalInstances > 0 ? Math.round((stats.stoppedInstances / stats.totalInstances) * 100) : 0}% of total`}
        />
        <MetricCard
          title="Total Disks"
          value={stats.totalDisks}
          icon={HardDrive}
          color="purple"
          subtitle="Storage volumes"
        />
        <MetricCard
          title="Total Storage"
          value={`${(stats.totalStorage / 1024).toFixed(2)} TB`}
          icon={HardDrive}
          color="blue"
          subtitle={`${stats.totalStorage.toFixed(2)} GB`}
        />
      </div>

      <MetricsChart metrics={metrics} cloudProvider={cloudProvider} />
    </div>
  );
};

