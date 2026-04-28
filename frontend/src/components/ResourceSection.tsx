import { Server } from 'lucide-react';
import type { CloudMetric } from '../services/api';

interface ResourceSectionProps {
  title: string;
  icon: typeof Server;
  metrics: CloudMetric[];
  color?: 'blue' | 'green' | 'orange' | 'purple' | 'red';
}

export const ResourceSection = ({ title, icon: Icon, metrics, color = 'blue' }: ResourceSectionProps) => {
  const calculateStats = () => {
    const stats: Record<string, number> = {};
    
    metrics.forEach((metric) => {
      const key = metric.metricType.split('_').pop() || 'total';
      stats[key] = (stats[key] || 0) + metric.value;
    });
    
    return stats;
  };

  const stats = calculateStats();

  if (metrics.length === 0) {
    return (
      <div className="bg-white dark:bg-gray-800 rounded-xl shadow-sm border border-gray-200 dark:border-gray-700 p-6">
        <div className="flex items-center gap-3 mb-4">
          <div className={`p-2 bg-${color}-500/10 rounded-lg`}>
            <Icon className={`w-5 h-5 text-${color}-600 dark:text-${color}-400`} />
          </div>
          <h3 className="text-lg font-semibold text-gray-900 dark:text-white">{title}</h3>
        </div>
        <p className="text-sm text-gray-500 dark:text-gray-400">No {title.toLowerCase()} data available</p>
      </div>
    );
  }

  return (
    <div className="bg-white dark:bg-gray-800 rounded-xl shadow-sm border border-gray-200 dark:border-gray-700 p-6">
      <div className="flex items-center gap-3 mb-6">
        <div className={`p-2 bg-${color}-500/10 rounded-lg`}>
          <Icon className={`w-5 h-5 text-${color}-600 dark:text-${color}-400`} />
        </div>
        <h3 className="text-lg font-semibold text-gray-900 dark:text-white">{title}</h3>
        <span className="ml-auto text-sm text-gray-500 dark:text-gray-400">
          {metrics.length} metrics
        </span>
      </div>
      
      <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
        {Object.entries(stats).slice(0, 3).map(([key, value]) => (
          <div key={key} className="bg-gray-50 dark:bg-gray-700 rounded-lg p-4">
            <p className="text-xs text-gray-500 dark:text-gray-400 mb-1 capitalize">
              {key.replace(/_/g, ' ')}
            </p>
            <p className="text-2xl font-bold text-gray-900 dark:text-white">
              {typeof value === 'number' ? value.toLocaleString() : value}
            </p>
          </div>
        ))}
      </div>
    </div>
  );
};
