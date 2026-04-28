import { useEffect, useState, useMemo } from 'react';
import {
  DollarSign,
  TrendingUp,
  TrendingDown,
  RefreshCw,
  Cloud,
  Server,
  Layers,
  BarChart3,
  PieChart as PieChartIcon,
  ArrowUpDown,
  Filter,
} from 'lucide-react';
import {
  ResponsiveContainer,
  BarChart,
  Bar,
  XAxis,
  YAxis,
  CartesianGrid,
  Tooltip,
  Legend,
  PieChart,
  Pie,
  Cell,
  ComposedChart,
  Area,
  Line,
} from 'recharts';
import { metricsApi, type CostSummary, type GcpInstanceDetails, type AzureInstanceDetails, type RegionPrice } from '../services/api';

// Cloud provider colors
const CLOUD_COLORS = {
  GCP: '#4285F4',
  Azure: '#0078D4',
  AWS: '#FF9900',
};

interface InstanceCost {
  cloud: string;
  name: string;
  type: string;
  region: string;
  status: string;
  estimatedMonthlyCost: number;
  hourlyRate: number;
  cpuCores?: number;
  memoryGb?: number;
}

interface PricingComparison {
  model: string;
  cloud: string;
  hourlyRate: number;
  monthlyRate: number;
  yearlyRate: number;
}

// Fallback pricing estimates based on machine type (used when live API unavailable)
const FALLBACK_PRICING: Record<string, Record<string, number>> = {
  GCP: {
    'e2-micro': 0.0084,
    'e2-small': 0.0168,
    'e2-medium': 0.0335,
    'e2-standard-2': 0.067,
    'e2-standard-4': 0.134,
    'e2-standard-8': 0.268,
    'n1-standard-1': 0.0475,
    'n1-standard-2': 0.095,
    'n2-standard-2': 0.0971,
    'n2-standard-4': 0.1942,
    default: 0.05,
  },
  Azure: {
    Standard_B1s: 0.0104,
    Standard_B1ms: 0.0207,
    Standard_B2s: 0.0416,
    Standard_D2s_v3: 0.096,
    Standard_D4s_v3: 0.192,
    Standard_D8s_v3: 0.384,
    Standard_E2s_v3: 0.126,
    default: 0.05,
  },
};

const HOURS_PER_MONTH = 730;

// Helper to get hourly rate from fallback or live pricing map
const getHourlyRate = (
  cloud: string,
  machineType: string,
  livePricing?: Record<string, number>
): number => {
  // Try live pricing first
  if (livePricing && livePricing[machineType]) {
    return livePricing[machineType];
  }
  // Fall back to static estimates
  const cloudPricing = FALLBACK_PRICING[cloud] || {};
  return cloudPricing[machineType] || cloudPricing['default'] || 0.05;
};

const formatCurrency = (value: number, currency = 'USD'): string => {
  return new Intl.NumberFormat('en-US', {
    style: 'currency',
    currency,
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  }).format(value);
};

// Summary Card Component
const SummaryCard = ({
  title,
  value,
  subtitle,
  icon: Icon,
  trend,
  color = 'primary',
}: {
  title: string;
  value: string;
  subtitle?: string;
  icon: React.ElementType;
  trend?: { value: number; isPositive: boolean };
  color?: 'primary' | 'emerald' | 'amber' | 'red';
}) => {
  const colorClasses = {
    primary: 'bg-primary-50 dark:bg-primary-900/20 text-primary-600 dark:text-primary-400',
    emerald: 'bg-emerald-50 dark:bg-emerald-900/20 text-emerald-600 dark:text-emerald-400',
    amber: 'bg-amber-50 dark:bg-amber-900/20 text-amber-600 dark:text-amber-400',
    red: 'bg-red-50 dark:bg-red-900/20 text-red-600 dark:text-red-400',
  };

  return (
    <div className="bg-white dark:bg-gray-800 rounded-xl border border-gray-200 dark:border-gray-700 p-6 shadow-sm">
      <div className="flex items-center justify-between">
        <div className={`p-3 rounded-lg ${colorClasses[color]}`}>
          <Icon className="w-6 h-6" />
        </div>
        {trend && (
          <div className={`flex items-center gap-1 text-sm ${trend.isPositive ? 'text-emerald-600' : 'text-red-600'}`}>
            {trend.isPositive ? <TrendingUp className="w-4 h-4" /> : <TrendingDown className="w-4 h-4" />}
            <span>{Math.abs(trend.value).toFixed(1)}%</span>
          </div>
        )}
      </div>
      <h3 className="mt-4 text-2xl font-bold text-gray-900 dark:text-white">{value}</h3>
      <p className="text-sm text-gray-500 dark:text-gray-400">{title}</p>
      {subtitle && <p className="text-xs text-gray-400 dark:text-gray-500 mt-1">{subtitle}</p>}
    </div>
  );
};

// Cloud Provider Badge
const CloudBadge = ({ cloud }: { cloud: string }) => {
  const colors: Record<string, string> = {
    GCP: 'bg-blue-100 text-blue-800 dark:bg-blue-900/30 dark:text-blue-300',
    Azure: 'bg-cyan-100 text-cyan-800 dark:bg-cyan-900/30 dark:text-cyan-300',
    AWS: 'bg-orange-100 text-orange-800 dark:bg-orange-900/30 dark:text-orange-300',
  };

  return (
    <span className={`px-2 py-1 rounded-full text-xs font-medium ${colors[cloud] || 'bg-gray-100 text-gray-800'}`}>
      {cloud}
    </span>
  );
};

export const MultiCloudCostAnalysis = () => {
  const [costSummaries, setCostSummaries] = useState<CostSummary[]>([]);
  const [gcpInstances, setGcpInstances] = useState<GcpInstanceDetails[]>([]);
  const [azureInstances, setAzureInstances] = useState<AzureInstanceDetails[]>([]);
  const [gcpPricing, setGcpPricing] = useState<RegionPrice[]>([]);
  const [azurePricing, setAzurePricing] = useState<RegionPrice[]>([]);
  const [pricingStatus, setPricingStatus] = useState<{ gcp: string; azure: string }>({ gcp: '', azure: '' });
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [selectedView, setSelectedView] = useState<'overview' | 'comparison' | 'breakdown'>('overview');
  const [sortBy, setSortBy] = useState<'cost' | 'name' | 'cloud'>('cost');
  const [filterCloud, setFilterCloud] = useState<string>('all');

  const fetchAllData = async () => {
    try {
      setLoading(true);
      setError(null);

      const [costResponse, gcpResponse, azureResponse, gcpPricingResponse, azurePricingResponse] = await Promise.allSettled([
        metricsApi.getCostSummary(),
        metricsApi.getGcpInstanceDetails(),
        metricsApi.getAzureInstanceDetails(),
        metricsApi.getGcpRegionPricing(),
        metricsApi.getAzureRegionPricing(),
      ]);

      if (costResponse.status === 'fulfilled') {
        setCostSummaries(costResponse.value.providers || []);
      }
      if (gcpResponse.status === 'fulfilled') {
        setGcpInstances(gcpResponse.value.instances || []);
      }
      if (azureResponse.status === 'fulfilled') {
        setAzureInstances(azureResponse.value.instances || []);
      }
      // Live pricing from APIs
      if (gcpPricingResponse.status === 'fulfilled') {
        setGcpPricing(gcpPricingResponse.value.regions || []);
        setPricingStatus(prev => ({ ...prev, gcp: gcpPricingResponse.value.status || 'ok' }));
        console.log('GCP Live Pricing:', gcpPricingResponse.value);
      }
      if (azurePricingResponse.status === 'fulfilled') {
        setAzurePricing(azurePricingResponse.value.regions || []);
        setPricingStatus(prev => ({ ...prev, azure: azurePricingResponse.value.status || 'ok' }));
        console.log('Azure Live Pricing:', azurePricingResponse.value);
      }
    } catch (err) {
      console.error('Error fetching data:', err);
      setError('Failed to load cost data. Check backend connectivity.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchAllData();
    const interval = setInterval(fetchAllData, 300000); // Refresh every 5 minutes
    return () => clearInterval(interval);
  }, []);

  // Calculate instance costs using live pricing where available
  const instanceCosts: InstanceCost[] = useMemo(() => {
    const costs: InstanceCost[] = [];
    
    // Build pricing map from live data
    const gcpLivePriceMap: Record<string, number> = {};
    gcpPricing.forEach(p => {
      // Use computePerHour as default rate for the region
      gcpLivePriceMap[p.region] = p.computePerHour;
    });
    
    const azureLivePriceMap: Record<string, number> = {};
    azurePricing.forEach(p => {
      azureLivePriceMap[p.region] = p.computePerHour;
    });

    // GCP instances
    gcpInstances.forEach((instance) => {
      // Try to get live price from region, otherwise use machine type fallback
      const livePriceByRegion = gcpLivePriceMap[instance.zone?.split('-').slice(0, 2).join('-')] || 0;
      const hourlyRate = livePriceByRegion > 0 ? livePriceByRegion : getHourlyRate('GCP', instance.machineType);
      costs.push({
        cloud: 'GCP',
        name: instance.name,
        type: instance.machineType,
        region: instance.zone,
        status: instance.status,
        hourlyRate,
        estimatedMonthlyCost: instance.status === 'RUNNING' ? hourlyRate * HOURS_PER_MONTH : 0,
      });
    });

    // Azure instances
    azureInstances.forEach((instance) => {
      // Try to get live price from region, otherwise use size fallback
      const regionKey = instance.region?.toLowerCase().replace(/\s/g, '');
      const livePriceByRegion = azureLivePriceMap[regionKey] || 0;
      const hourlyRate = livePriceByRegion > 0 ? livePriceByRegion : getHourlyRate('Azure', instance.size);
      costs.push({
        cloud: 'Azure',
        name: instance.name,
        type: instance.size,
        region: instance.region,
        status: instance.powerState,
        hourlyRate,
        estimatedMonthlyCost: instance.powerState === 'running' ? hourlyRate * HOURS_PER_MONTH : 0,
      });
    });

    return costs;
  }, [gcpInstances, azureInstances, gcpPricing, azurePricing]);

  // Filter and sort instances
  const filteredInstances = useMemo(() => {
    let filtered = [...instanceCosts];

    if (filterCloud !== 'all') {
      filtered = filtered.filter((i) => i.cloud === filterCloud);
    }

    filtered.sort((a, b) => {
      if (sortBy === 'cost') return b.estimatedMonthlyCost - a.estimatedMonthlyCost;
      if (sortBy === 'name') return a.name.localeCompare(b.name);
      if (sortBy === 'cloud') return a.cloud.localeCompare(b.cloud);
      return 0;
    });

    return filtered;
  }, [instanceCosts, filterCloud, sortBy]);

  // Calculate totals
  const totals = useMemo(() => {
    const totalMTD = costSummaries.reduce((sum, s) => sum + (s.totalAmount || 0), 0);
    const totalForecast = costSummaries.reduce((sum, s) => sum + (s.forecastAmount || 0), 0);
    const totalInstances = gcpInstances.length + azureInstances.length;
    const runningInstances =
      gcpInstances.filter((i) => i.status === 'RUNNING').length +
      azureInstances.filter((i) => i.powerState === 'running').length;
    const estimatedMonthly = instanceCosts.reduce((sum, i) => sum + i.estimatedMonthlyCost, 0);

    return { totalMTD, totalForecast, totalInstances, runningInstances, estimatedMonthly };
  }, [costSummaries, gcpInstances, azureInstances, instanceCosts]);

  // Cloud comparison data for charts
  const cloudComparisonData = useMemo(() => {
    const data: { cloud: string; actual: number; forecast: number; instances: number }[] = [];

    costSummaries.forEach((summary) => {
      data.push({
        cloud: summary.cloud.toUpperCase(),
        actual: summary.totalAmount || 0,
        forecast: summary.forecastAmount || 0,
        instances:
          summary.cloud.toLowerCase() === 'gcp'
            ? gcpInstances.length
            : summary.cloud.toLowerCase() === 'azure'
              ? azureInstances.length
              : 0,
      });
    });

    return data;
  }, [costSummaries, gcpInstances, azureInstances]);

  // Cost by cloud for pie chart
  const costByCloud = useMemo(() => {
    return costSummaries.map((s) => ({
      name: s.cloud.toUpperCase(),
      value: s.totalAmount || 0,
      color: CLOUD_COLORS[s.cloud.toUpperCase() as keyof typeof CLOUD_COLORS] || '#6B7280',
    }));
  }, [costSummaries]);

  // Daily cost trend (combined)
  const dailyCostTrend = useMemo(() => {
    const dateMap: Record<string, Record<string, number>> = {};

    costSummaries.forEach((summary) => {
      summary.dailyCosts?.forEach((day) => {
        if (!dateMap[day.date]) {
          dateMap[day.date] = {};
        }
        dateMap[day.date][summary.cloud.toUpperCase()] = day.amount;
      });
    });

    return Object.entries(dateMap)
      .map(([date, costs]) => ({
        date,
        ...costs,
        total: Object.values(costs).reduce((sum, v) => sum + v, 0),
      }))
      .sort((a, b) => a.date.localeCompare(b.date));
  }, [costSummaries]);

  // Pricing models comparison
  const pricingComparison: PricingComparison[] = useMemo(() => {
    const comparisons: PricingComparison[] = [];

    // Generate pricing model comparisons for standard instance types
    const standardTypes = [
      { gcp: 'e2-standard-2', azure: 'Standard_D2s_v3', label: '2 vCPU, 8 GB RAM' },
      { gcp: 'e2-standard-4', azure: 'Standard_D4s_v3', label: '4 vCPU, 16 GB RAM' },
      { gcp: 'e2-standard-8', azure: 'Standard_D8s_v3', label: '8 vCPU, 32 GB RAM' },
    ];

    standardTypes.forEach((type) => {
      const gcpHourly = FALLBACK_PRICING.GCP[type.gcp] || 0;
      const azureHourly = FALLBACK_PRICING.Azure[type.azure] || 0;

      comparisons.push({
        model: `${type.label} (GCP)`,
        cloud: 'GCP',
        hourlyRate: gcpHourly,
        monthlyRate: gcpHourly * HOURS_PER_MONTH,
        yearlyRate: gcpHourly * HOURS_PER_MONTH * 12,
      });

      comparisons.push({
        model: `${type.label} (Azure)`,
        cloud: 'Azure',
        hourlyRate: azureHourly,
        monthlyRate: azureHourly * HOURS_PER_MONTH,
        yearlyRate: azureHourly * HOURS_PER_MONTH * 12,
      });
    });

    return comparisons;
  }, []);

  if (loading && costSummaries.length === 0) {
    return (
      <div className="flex items-center justify-center h-64">
        <div className="text-center">
          <RefreshCw className="w-8 h-8 animate-spin text-primary-600 mx-auto" />
          <p className="mt-4 text-gray-500 dark:text-gray-400">Loading cost analysis...</p>
        </div>
      </div>
    );
  }

  return (
    <div className="space-y-6">
      {/* Header */}
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
        <div className="flex items-center gap-3">
          <div className="p-3 bg-gradient-to-br from-primary-500 to-primary-600 rounded-xl shadow-lg">
            <BarChart3 className="w-7 h-7 text-white" />
          </div>
          <div>
            <h1 className="text-2xl font-bold text-gray-900 dark:text-white">Multi-Cloud Cost Analysis</h1>
            <p className="text-sm text-gray-500 dark:text-gray-400">
              Compare costs and optimize spending across cloud providers
            </p>
            {/* Live Pricing Status Indicator */}
            <div className="flex gap-3 mt-1">
              <span className={`text-xs font-medium px-2 py-0.5 rounded ${
                pricingStatus.gcp === 'ok' 
                  ? 'bg-green-100 text-green-700 dark:bg-green-900/30 dark:text-green-400' 
                  : 'bg-yellow-100 text-yellow-700 dark:bg-yellow-900/30 dark:text-yellow-400'
              }`}>
                GCP: {pricingStatus.gcp === 'ok' ? '🟢 Live Pricing' : '🟡 Fallback'}
              </span>
              <span className={`text-xs font-medium px-2 py-0.5 rounded ${
                pricingStatus.azure === 'ok' 
                  ? 'bg-green-100 text-green-700 dark:bg-green-900/30 dark:text-green-400' 
                  : 'bg-yellow-100 text-yellow-700 dark:bg-yellow-900/30 dark:text-yellow-400'
              }`}>
                Azure: {pricingStatus.azure === 'ok' ? '🟢 Live Pricing' : '🟡 Fallback'}
              </span>
            </div>
          </div>
        </div>

        <div className="flex items-center gap-3">
          <div className="flex bg-gray-100 dark:bg-gray-800 rounded-lg p-1">
            {(['overview', 'comparison', 'breakdown'] as const).map((view) => (
              <button
                key={view}
                onClick={() => setSelectedView(view)}
                className={`px-4 py-2 text-sm font-medium rounded-md transition-colors ${
                  selectedView === view
                    ? 'bg-white dark:bg-gray-700 text-primary-600 dark:text-primary-400 shadow-sm'
                    : 'text-gray-600 dark:text-gray-400 hover:text-gray-900 dark:hover:text-white'
                }`}
              >
                {view.charAt(0).toUpperCase() + view.slice(1)}
              </button>
            ))}
          </div>

          <button
            onClick={fetchAllData}
            disabled={loading}
            className="flex items-center gap-2 px-4 py-2 bg-primary-600 text-white rounded-lg hover:bg-primary-700 disabled:opacity-50 transition-colors"
          >
            <RefreshCw className={`w-4 h-4 ${loading ? 'animate-spin' : ''}`} />
            Refresh
          </button>
        </div>
      </div>

      {error && (
        <div className="bg-red-50 dark:bg-red-900/20 border border-red-200 dark:border-red-800 text-red-700 dark:text-red-300 rounded-lg p-4">
          {error}
        </div>
      )}

      {/* Summary Cards */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        <SummaryCard
          title="Month-to-Date Spend"
          value={formatCurrency(totals.totalMTD)}
          subtitle="Across all providers"
          icon={DollarSign}
          color="primary"
        />
        <SummaryCard
          title="Forecasted Monthly"
          value={formatCurrency(totals.totalForecast)}
          subtitle="Based on current usage"
          icon={TrendingUp}
          color="emerald"
        />
        <SummaryCard
          title="Total Instances"
          value={`${totals.runningInstances}/${totals.totalInstances}`}
          subtitle="Running / Total"
          icon={Server}
          color="amber"
        />
        <SummaryCard
          title="Estimated Compute"
          value={formatCurrency(totals.estimatedMonthly)}
          subtitle="Per month (running)"
          icon={Cloud}
          color="primary"
        />
      </div>

      {/* Overview View */}
      {selectedView === 'overview' && (
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
          {/* Cost Distribution Pie Chart */}
          <div className="bg-white dark:bg-gray-800 rounded-xl border border-gray-200 dark:border-gray-700 p-6">
            <div className="flex items-center gap-2 mb-4">
              <PieChartIcon className="w-5 h-5 text-primary-600" />
              <h3 className="text-lg font-semibold text-gray-900 dark:text-white">Cost Distribution</h3>
            </div>
            {costByCloud.length === 0 ? (
              <p className="text-gray-500 dark:text-gray-400 text-center py-12">No cost data available</p>
            ) : (
              <ResponsiveContainer width="100%" height={300}>
                <PieChart>
                  <Pie
                    data={costByCloud}
                    cx="50%"
                    cy="50%"
                    innerRadius={60}
                    outerRadius={100}
                    paddingAngle={5}
                    dataKey="value"
                    label={({ name, percent }) => `${name} ${((percent || 0) * 100).toFixed(0)}%`}
                  >
                    {costByCloud.map((entry, index) => (
                      <Cell key={`cell-${index}`} fill={entry.color} />
                    ))}
                  </Pie>
                  <Tooltip formatter={(value: number) => formatCurrency(value)} />
                  <Legend />
                </PieChart>
              </ResponsiveContainer>
            )}
          </div>

          {/* Cloud Comparison Bar Chart */}
          <div className="bg-white dark:bg-gray-800 rounded-xl border border-gray-200 dark:border-gray-700 p-6">
            <div className="flex items-center gap-2 mb-4">
              <BarChart3 className="w-5 h-5 text-primary-600" />
              <h3 className="text-lg font-semibold text-gray-900 dark:text-white">Cloud Comparison</h3>
            </div>
            {cloudComparisonData.length === 0 ? (
              <p className="text-gray-500 dark:text-gray-400 text-center py-12">No comparison data available</p>
            ) : (
              <ResponsiveContainer width="100%" height={300}>
                <BarChart data={cloudComparisonData}>
                  <CartesianGrid strokeDasharray="3 3" />
                  <XAxis dataKey="cloud" />
                  <YAxis />
                  <Tooltip formatter={(value: number) => formatCurrency(value)} />
                  <Legend />
                  <Bar dataKey="actual" name="MTD Actual" fill="#4285F4" />
                  <Bar dataKey="forecast" name="Forecast" fill="#10B981" />
                </BarChart>
              </ResponsiveContainer>
            )}
          </div>

          {/* Daily Cost Trend */}
          <div className="lg:col-span-2 bg-white dark:bg-gray-800 rounded-xl border border-gray-200 dark:border-gray-700 p-6">
            <div className="flex items-center gap-2 mb-4">
              <TrendingUp className="w-5 h-5 text-primary-600" />
              <h3 className="text-lg font-semibold text-gray-900 dark:text-white">Daily Cost Trend</h3>
            </div>
            {dailyCostTrend.length === 0 ? (
              <p className="text-gray-500 dark:text-gray-400 text-center py-12">No trend data available</p>
            ) : (
              <ResponsiveContainer width="100%" height={300}>
                <ComposedChart data={dailyCostTrend}>
                  <CartesianGrid strokeDasharray="3 3" />
                  <XAxis dataKey="date" />
                  <YAxis />
                  <Tooltip formatter={(value: number) => formatCurrency(value)} />
                  <Legend />
                  <Area type="monotone" dataKey="total" name="Total" fill="#E5E7EB" stroke="#6B7280" />
                  <Line type="monotone" dataKey="GCP" stroke="#4285F4" strokeWidth={2} dot={false} />
                  <Line type="monotone" dataKey="AZURE" stroke="#0078D4" strokeWidth={2} dot={false} />
                </ComposedChart>
              </ResponsiveContainer>
            )}
          </div>
        </div>
      )}

      {/* Comparison View */}
      {selectedView === 'comparison' && (
        <div className="space-y-6">
          {/* Pricing Model Comparison */}
          <div className="bg-white dark:bg-gray-800 rounded-xl border border-gray-200 dark:border-gray-700 p-6">
            <div className="flex items-center gap-2 mb-4">
              <Layers className="w-5 h-5 text-primary-600" />
              <h3 className="text-lg font-semibold text-gray-900 dark:text-white">Pricing Model Comparison</h3>
              <span className="text-xs text-gray-500 dark:text-gray-400">(On-Demand pricing)</span>
            </div>
            <ResponsiveContainer width="100%" height={400}>
              <BarChart data={pricingComparison} layout="vertical">
                <CartesianGrid strokeDasharray="3 3" />
                <XAxis type="number" tickFormatter={(value) => `$${value.toFixed(0)}`} />
                <YAxis dataKey="model" type="category" width={180} />
                <Tooltip
                  formatter={(value: number, name: string) => [
                    formatCurrency(value),
                    name === 'monthlyRate' ? 'Monthly' : 'Yearly',
                  ]}
                />
                <Legend />
                <Bar dataKey="monthlyRate" name="Monthly Cost" fill="#4285F4" />
              </BarChart>
            </ResponsiveContainer>
          </div>

          {/* Cost Savings Opportunities */}
          <div className="bg-gradient-to-r from-emerald-50 to-teal-50 dark:from-emerald-900/20 dark:to-teal-900/20 rounded-xl border border-emerald-200 dark:border-emerald-800 p-6">
            <div className="flex items-center gap-2 mb-4">
              <TrendingDown className="w-5 h-5 text-emerald-600" />
              <h3 className="text-lg font-semibold text-emerald-900 dark:text-emerald-100">Cost Optimization Tips</h3>
            </div>
            <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
              <div className="bg-white/60 dark:bg-gray-800/60 rounded-lg p-4">
                <h4 className="font-medium text-emerald-800 dark:text-emerald-200">Reserved Instances</h4>
                <p className="text-sm text-emerald-700 dark:text-emerald-300 mt-1">
                  Save up to 72% with 3-year commitments on predictable workloads
                </p>
              </div>
              <div className="bg-white/60 dark:bg-gray-800/60 rounded-lg p-4">
                <h4 className="font-medium text-emerald-800 dark:text-emerald-200">Spot/Preemptible</h4>
                <p className="text-sm text-emerald-700 dark:text-emerald-300 mt-1">
                  Use spot instances for fault-tolerant workloads, save 60-90%
                </p>
              </div>
              <div className="bg-white/60 dark:bg-gray-800/60 rounded-lg p-4">
                <h4 className="font-medium text-emerald-800 dark:text-emerald-200">Right-sizing</h4>
                <p className="text-sm text-emerald-700 dark:text-emerald-300 mt-1">
                  Analyze usage patterns and downsize over-provisioned instances
                </p>
              </div>
            </div>
          </div>
        </div>
      )}

      {/* Breakdown View */}
      {selectedView === 'breakdown' && (
        <div className="space-y-6">
          {/* Filters */}
          <div className="flex flex-wrap items-center gap-4">
            <div className="flex items-center gap-2">
              <Filter className="w-4 h-4 text-gray-500" />
              <select
                value={filterCloud}
                onChange={(e) => setFilterCloud(e.target.value)}
                className="px-3 py-2 bg-white dark:bg-gray-800 border border-gray-300 dark:border-gray-600 rounded-lg text-sm"
              >
                <option value="all">All Clouds</option>
                <option value="GCP">GCP</option>
                <option value="Azure">Azure</option>
              </select>
            </div>
            <div className="flex items-center gap-2">
              <ArrowUpDown className="w-4 h-4 text-gray-500" />
              <select
                value={sortBy}
                onChange={(e) => setSortBy(e.target.value as 'cost' | 'name' | 'cloud')}
                className="px-3 py-2 bg-white dark:bg-gray-800 border border-gray-300 dark:border-gray-600 rounded-lg text-sm"
              >
                <option value="cost">Sort by Cost</option>
                <option value="name">Sort by Name</option>
                <option value="cloud">Sort by Cloud</option>
              </select>
            </div>
          </div>

          {/* Instance Cost Table */}
          <div className="bg-white dark:bg-gray-800 rounded-xl border border-gray-200 dark:border-gray-700 overflow-hidden">
            <div className="px-6 py-4 border-b border-gray-200 dark:border-gray-700">
              <div className="flex items-center gap-2">
                <Server className="w-5 h-5 text-primary-600" />
                <h3 className="text-lg font-semibold text-gray-900 dark:text-white">Instance Cost Breakdown</h3>
                <span className="text-sm text-gray-500 dark:text-gray-400">
                  ({filteredInstances.length} instances)
                </span>
              </div>
            </div>

            {filteredInstances.length === 0 ? (
              <div className="p-12 text-center text-gray-500 dark:text-gray-400">No instances found</div>
            ) : (
              <div className="overflow-x-auto">
                <table className="w-full">
                  <thead className="bg-gray-50 dark:bg-gray-900/50">
                    <tr>
                      <th className="px-6 py-3 text-left text-xs font-medium text-gray-500 dark:text-gray-400 uppercase tracking-wider">
                        Instance
                      </th>
                      <th className="px-6 py-3 text-left text-xs font-medium text-gray-500 dark:text-gray-400 uppercase tracking-wider">
                        Cloud
                      </th>
                      <th className="px-6 py-3 text-left text-xs font-medium text-gray-500 dark:text-gray-400 uppercase tracking-wider">
                        Type
                      </th>
                      <th className="px-6 py-3 text-left text-xs font-medium text-gray-500 dark:text-gray-400 uppercase tracking-wider">
                        Region
                      </th>
                      <th className="px-6 py-3 text-left text-xs font-medium text-gray-500 dark:text-gray-400 uppercase tracking-wider">
                        Status
                      </th>
                      <th className="px-6 py-3 text-right text-xs font-medium text-gray-500 dark:text-gray-400 uppercase tracking-wider">
                        Hourly
                      </th>
                      <th className="px-6 py-3 text-right text-xs font-medium text-gray-500 dark:text-gray-400 uppercase tracking-wider">
                        Monthly Est.
                      </th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-gray-200 dark:divide-gray-700">
                    {filteredInstances.map((instance, idx) => (
                      <tr key={`${instance.cloud}-${instance.name}-${idx}`} className="hover:bg-gray-50 dark:hover:bg-gray-900/30">
                        <td className="px-6 py-4 whitespace-nowrap">
                          <div className="flex items-center gap-2">
                            <Server className="w-4 h-4 text-gray-400" />
                            <span className="font-medium text-gray-900 dark:text-white">{instance.name}</span>
                          </div>
                        </td>
                        <td className="px-6 py-4 whitespace-nowrap">
                          <CloudBadge cloud={instance.cloud} />
                        </td>
                        <td className="px-6 py-4 whitespace-nowrap text-sm text-gray-500 dark:text-gray-400">
                          {instance.type}
                        </td>
                        <td className="px-6 py-4 whitespace-nowrap text-sm text-gray-500 dark:text-gray-400">
                          {instance.region}
                        </td>
                        <td className="px-6 py-4 whitespace-nowrap">
                          <span
                            className={`px-2 py-1 rounded-full text-xs font-medium ${
                              instance.status === 'RUNNING' || instance.status === 'running'
                                ? 'bg-emerald-100 text-emerald-800 dark:bg-emerald-900/30 dark:text-emerald-300'
                                : 'bg-gray-100 text-gray-800 dark:bg-gray-700 dark:text-gray-300'
                            }`}
                          >
                            {instance.status}
                          </span>
                        </td>
                        <td className="px-6 py-4 whitespace-nowrap text-sm text-right text-gray-900 dark:text-white">
                          {formatCurrency(instance.hourlyRate)}
                        </td>
                        <td className="px-6 py-4 whitespace-nowrap text-sm text-right font-medium text-gray-900 dark:text-white">
                          {formatCurrency(instance.estimatedMonthlyCost)}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                  <tfoot className="bg-gray-50 dark:bg-gray-900/50">
                    <tr>
                      <td colSpan={6} className="px-6 py-4 text-right font-medium text-gray-900 dark:text-white">
                        Total Monthly Estimate:
                      </td>
                      <td className="px-6 py-4 text-right font-bold text-primary-600 dark:text-primary-400">
                        {formatCurrency(filteredInstances.reduce((sum, i) => sum + i.estimatedMonthlyCost, 0))}
                      </td>
                    </tr>
                  </tfoot>
                </table>
              </div>
            )}
          </div>
        </div>
      )}
    </div>
  );
};

export default MultiCloudCostAnalysis;
