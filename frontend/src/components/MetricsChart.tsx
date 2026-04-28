import { useMemo } from 'react';
import {
  BarChart,
  Bar,
  XAxis,
  YAxis,
  CartesianGrid,
  Tooltip,
  Legend,
  ResponsiveContainer,
  PieChart,
  Pie,
  Cell,
} from 'recharts';
import type { CloudMetric } from '../services/api';

interface MetricsChartProps {
  metrics: CloudMetric[];
  cloudProvider: 'gcp' | 'azure';
}

const COLORS = ['#0ea5e9', '#10b981', '#f59e0b', '#ef4444', '#8b5cf6'];

export const MetricsChart = ({ metrics, cloudProvider }: MetricsChartProps) => {
  const computeData = useMemo(() => {
    const zoneData: Record<string, { zone: string; running: number; stopped: number; total: number }> = {};

    metrics
      .filter((m) => m.metricType.includes('compute'))
      .forEach((metric) => {
        const zone = metric.labels.zone || metric.labels.region || 'Unknown';
        if (!zoneData[zone]) {
          zoneData[zone] = { zone, running: 0, stopped: 0, total: 0 };
        }

        if (metric.metricType.includes('running')) {
          zoneData[zone].running += metric.value;
        } else if (metric.metricType.includes('stopped')) {
          zoneData[zone].stopped += metric.value;
        } else if (metric.metricType.includes('total')) {
          zoneData[zone].total += metric.value;
        }
      });

    return Object.values(zoneData);
  }, [metrics]);

  const storageData = useMemo(() => {
    const diskData: Record<string, { name: string; value: number }> = {};

    metrics
      .filter((m) => m.metricType.includes('disk') && m.metricType.includes('usage'))
      .forEach((metric) => {
        const type = metric.labels.disk_type || 'Unknown';
        const zone = metric.labels.zone || metric.labels.region || '';
        const key = `${type} (${zone})`;
        diskData[key] = {
          name: key,
          value: (diskData[key]?.value || 0) + metric.value,
        };
      });

    return Object.values(diskData).slice(0, 10); // Top 10
  }, [metrics]);

  const instanceStatusData = useMemo(() => {
    let running = 0;
    let stopped = 0;

    metrics
      .filter((m) => m.metricType.includes('compute'))
      .forEach((metric) => {
        if (metric.metricType.includes('running')) {
          running += metric.value;
        } else if (metric.metricType.includes('stopped')) {
          stopped += metric.value;
        }
      });

    return [
      { name: 'Running', value: running },
      { name: 'Stopped', value: stopped },
    ];
  }, [metrics]);

  if (metrics.length === 0) {
    return (
      <div className="bg-white dark:bg-gray-800 rounded-xl shadow-sm border border-gray-200 dark:border-gray-700 p-8 text-center">
        <p className="text-gray-500 dark:text-gray-400">No metrics data available</p>
      </div>
    );
  }

  return (
    <div className="space-y-6">
      {/* Instance Status Pie Chart */}
      <div className="bg-white dark:bg-gray-800 rounded-xl shadow-sm border border-gray-200 dark:border-gray-700 p-6">
        <h3 className="text-lg font-semibold text-gray-900 dark:text-white mb-4">
          Instance Status Distribution
        </h3>
        <ResponsiveContainer width="100%" height={300}>
          <PieChart>
            <Pie
              data={instanceStatusData}
              cx="50%"
              cy="50%"
              labelLine={false}
              label={({ name, percent }) => `${name}: ${((percent || 0) * 100).toFixed(0)}%`}
              outerRadius={80}
              fill="#8884d8"
              dataKey="value"
            >
              {instanceStatusData.map((_, index) => (
                <Cell key={`cell-${index}`} fill={COLORS[index % COLORS.length]} />
              ))}
            </Pie>
            <Tooltip />
          </PieChart>
        </ResponsiveContainer>
      </div>

      {/* Compute Metrics by Zone/Region */}
      {computeData.length > 0 && (
        <div className="bg-white dark:bg-gray-800 rounded-xl shadow-sm border border-gray-200 dark:border-gray-700 p-6">
          <h3 className="text-lg font-semibold text-gray-900 dark:text-white mb-4">
            Compute Instances by {cloudProvider === 'gcp' ? 'Zone' : 'Region'}
          </h3>
          <ResponsiveContainer width="100%" height={400}>
            <BarChart data={computeData}>
              <CartesianGrid strokeDasharray="3 3" />
              <XAxis dataKey="zone" />
              <YAxis />
              <Tooltip />
              <Legend />
              <Bar dataKey="running" fill="#10b981" name="Running" />
              <Bar dataKey="stopped" fill="#f59e0b" name="Stopped" />
              <Bar dataKey="total" fill="#0ea5e9" name="Total" />
            </BarChart>
          </ResponsiveContainer>
        </div>
      )}

      {/* Storage Usage */}
      {storageData.length > 0 && (
        <div className="bg-white dark:bg-gray-800 rounded-xl shadow-sm border border-gray-200 dark:border-gray-700 p-6">
          <h3 className="text-lg font-semibold text-gray-900 dark:text-white mb-4">
            Storage Usage by Disk Type (GB)
          </h3>
          <ResponsiveContainer width="100%" height={400}>
            <BarChart data={storageData} layout="vertical">
              <CartesianGrid strokeDasharray="3 3" />
              <XAxis type="number" />
              <YAxis dataKey="name" type="category" width={150} />
              <Tooltip />
              <Bar dataKey="value" fill="#8b5cf6" />
            </BarChart>
          </ResponsiveContainer>
        </div>
      )}
    </div>
  );
};

