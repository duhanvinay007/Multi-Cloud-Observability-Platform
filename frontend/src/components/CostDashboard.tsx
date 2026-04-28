import { useEffect, useMemo, useState } from 'react';
import { Wallet, TrendingUp, RefreshCw, AlertTriangle, Coins } from 'lucide-react';
import { metricsApi, type CostSummary } from '../services/api';
import {
  ResponsiveContainer,
  LineChart,
  Line,
  XAxis,
  YAxis,
  CartesianGrid,
  Tooltip,
  BarChart,
  Bar,
} from 'recharts';
import { RegionCostExplorer } from './RegionCostExplorer';

const currencyValue = (value?: number, currency = 'USD') =>
  value === undefined ? '-' : `${currency} ${value.toFixed(2)}`;

const ProviderCard = ({ summary }: { summary: CostSummary }) => {
  const dailyData = useMemo(
    () =>
      summary.dailyCosts?.map((item) => ({
        date: item.date,
        amount: item.amount,
      })) || [],
    [summary.dailyCosts]
  );

  const serviceData =
    summary.topServices?.map((item) => ({
      name: item.name,
      amount: item.amount,
    })) || [];

  return (
    <div className="bg-white dark:bg-gray-800 rounded-xl border border-gray-200 dark:border-gray-700 shadow-sm p-6 space-y-6">
      <div className="flex items-center justify-between">
        <div className="flex items-center gap-3">
          <div className="p-2 bg-primary-600 rounded-lg">
            <Wallet className="w-5 h-5 text-white" />
          </div>
          <div>
            <h3 className="text-xl font-semibold text-gray-900 dark:text-white uppercase">
              {summary.cloud}
            </h3>
            <p className="text-sm text-gray-500 dark:text-gray-400">
              {summary.periodStart ? `MTD: ${summary.periodStart} → ${summary.periodEnd}` : 'No billing window detected'}
            </p>
          </div>
        </div>
        {summary.status && summary.status !== 'ok' && (
          <div className="flex items-center gap-2 text-amber-600 dark:text-amber-400 text-sm">
            <AlertTriangle className="w-4 h-4" />
            <span>{summary.status}</span>
          </div>
        )}
      </div>

      <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
        <div className="bg-primary-50 dark:bg-primary-900/20 rounded-lg p-4">
          <p className="text-xs text-primary-700 dark:text-primary-200">Month-to-date</p>
          <p className="text-2xl font-bold text-primary-800 dark:text-primary-100 mt-1">
            {currencyValue(summary.totalAmount, summary.currency)}
          </p>
        </div>
        <div className="bg-emerald-50 dark:bg-emerald-900/20 rounded-lg p-4">
          <p className="text-xs text-emerald-700 dark:text-emerald-200">Forecast (month)</p>
          <p className="text-2xl font-bold text-emerald-800 dark:text-emerald-100 mt-1">
            {currencyValue(summary.forecastAmount, summary.currency)}
          </p>
        </div>
        <div className="bg-amber-50 dark:bg-amber-900/20 rounded-lg p-4">
          <p className="text-xs text-amber-700 dark:text-amber-200">Daily average</p>
          <p className="text-2xl font-bold text-amber-800 dark:text-amber-100 mt-1">
            {currencyValue(summary.dailyAverage, summary.currency)}
          </p>
        </div>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
        <div className="bg-gray-50 dark:bg-gray-900/40 rounded-lg p-4">
          <div className="flex items-center gap-2 mb-3">
            <TrendingUp className="w-4 h-4 text-primary-600" />
            <p className="text-sm font-semibold text-gray-800 dark:text-gray-100">Daily spend</p>
          </div>
          {dailyData.length === 0 ? (
            <p className="text-sm text-gray-500 dark:text-gray-400">No cost data yet.</p>
          ) : (
            <ResponsiveContainer width="100%" height={260}>
              <LineChart data={dailyData}>
                <CartesianGrid strokeDasharray="3 3" />
                <XAxis dataKey="date" hide />
                <YAxis />
                <Tooltip />
                <Line type="monotone" dataKey="amount" stroke="#0ea5e9" strokeWidth={2} dot={false} />
              </LineChart>
            </ResponsiveContainer>
          )}
        </div>

        <div className="bg-gray-50 dark:bg-gray-900/40 rounded-lg p-4">
          <div className="flex items-center gap-2 mb-3">
            <Coins className="w-4 h-4 text-primary-600" />
            <p className="text-sm font-semibold text-gray-800 dark:text-gray-100">Top services</p>
          </div>
          {serviceData.length === 0 ? (
            <p className="text-sm text-gray-500 dark:text-gray-400">No breakdown available.</p>
          ) : (
            <ResponsiveContainer width="100%" height={260}>
              <BarChart data={serviceData} layout="vertical">
                <CartesianGrid strokeDasharray="3 3" />
                <XAxis type="number" />
                <YAxis dataKey="name" type="category" width={140} />
                <Tooltip />
                <Bar dataKey="amount" fill="#8b5cf6" />
              </BarChart>
            </ResponsiveContainer>
          )}
        </div>
      </div>
    </div>
  );
};

export const CostDashboard = () => {
  const [summaries, setSummaries] = useState<CostSummary[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const fetchData = async () => {
    try {
      setLoading(true);
      setError(null);
      const response = await metricsApi.getCostSummary();
      setSummaries(response.providers || []);
    } catch (err) {
      console.error(err);
      setError('Cost data fetch failed. Check backend billing configuration.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchData();
    const id = setInterval(fetchData, 300_000); // avoid rate limits
    return () => clearInterval(id);
  }, []);

  return (
    <div className="space-y-10">
      <section className="space-y-6">
        <div className="flex items-center justify-between">
          <div className="flex items-center gap-3">
            <div className="p-2 bg-primary-600 rounded-lg">
              <Wallet className="w-6 h-6 text-white" />
            </div>
            <div>
              <h2 className="text-2xl font-bold text-gray-900 dark:text-white">Cloud cost overview</h2>
              <p className="text-sm text-gray-500 dark:text-gray-400">
                MTD, forecast, and top drivers across your configured providers
              </p>
            </div>
          </div>
          <button
            onClick={fetchData}
            disabled={loading}
            className="flex items-center gap-2 px-4 py-2 bg-primary-600 text-white rounded-lg hover:bg-primary-700 disabled:opacity-50 disabled:cursor-not-allowed transition-colors"
          >
            <RefreshCw className={`w-4 h-4 ${loading ? 'animate-spin' : ''}`} />
            Refresh
          </button>
        </div>

        {error && (
          <div className="bg-red-50 dark:bg-red-900/20 border border-red-200 dark:border-red-800 text-red-800 dark:text-red-100 rounded-lg p-4">
            {error}
          </div>
        )}

        {loading && summaries.length === 0 ? (
          <div className="bg-white dark:bg-gray-800 rounded-xl border border-gray-200 dark:border-gray-700 p-12 text-center">
            <RefreshCw className="w-6 h-6 animate-spin text-primary-600 mx-auto" />
            <p className="mt-3 text-sm text-gray-500 dark:text-gray-400">Loading cost data...</p>
          </div>
        ) : summaries.length === 0 ? (
          <div className="bg-white dark:bg-gray-800 rounded-xl border border-gray-200 dark:border-gray-700 p-12 text-center">
            <p className="text-sm text-gray-500 dark:text-gray-400">
              No cost providers configured. Add billing to see live spend.
            </p>
          </div>
        ) : (
          <div className="space-y-4">
            {summaries.map((summary) => (
              <ProviderCard key={summary.cloud} summary={summary} />
            ))}
          </div>
        )}
      </section>

      <section className="space-y-4 border-t border-gray-200 dark:border-gray-800 pt-6">
        <RegionCostExplorer />
      </section>
    </div>
  );
};
