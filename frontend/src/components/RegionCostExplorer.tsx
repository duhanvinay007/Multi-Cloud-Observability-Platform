import { useEffect, useMemo, useState } from 'react';
import {
  Globe2,
  Calculator,
  SlidersHorizontal,
  MapPin,
  ArrowUpRight,
  Info,
  TrendingDown,
  RefreshCw,
  Loader2,
} from 'lucide-react';
import { ResponsiveContainer, BarChart, Bar, XAxis, YAxis, CartesianGrid, Tooltip } from 'recharts';

const API_BASE = import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080/api/metrics';

type CloudKey = 'all' | 'aws' | 'gcp' | 'azure';

type RegionPricing = {
  id: string;
  cloud: 'AWS' | 'GCP' | 'Azure';
  region: string;
  name: string;
  computePerHour: number;
  storagePerGbMonth: number;
  egressPerGb: number;
  currency: string;
};

type UsageModel = {
  instanceCount: number;
  hoursPerMonth: number;
  storageGb: number;
  egressGb: number;
};

type ComputedRegion = RegionPricing & {
  computeCost: number;
  storageCost: number;
  egressCost: number;
  totalCost: number;
};

type SortKey = 'totalCost' | 'computeCost' | 'egressCost';

type ApiRegionPrice = {
  cloud: string;
  region: string;
  name: string;
  computePerHour: number;
  storagePerGbMonth: number;
  egressPerGb: number;
  currency: string;
};

type PricingApiResponse = {
  regions: ApiRegionPrice[];
  generatedAt: string;
  status: string;
  message?: string;
};

// Static fallback catalog (used when API is unavailable)
const fallbackPricingCatalog: RegionPricing[] = [
  // AWS on-demand (approx. m6i.large + S3 standard + egress tier 1)
  {
    id: 'aws-us-east-1',
    cloud: 'AWS',
    region: 'us-east-1',
    name: 'N. Virginia',
    computePerHour: 0.092,
    storagePerGbMonth: 0.023,
    egressPerGb: 0.09,
    currency: 'USD',
  },
  {
    id: 'aws-us-west-2',
    cloud: 'AWS',
    region: 'us-west-2',
    name: 'Oregon',
    computePerHour: 0.096,
    storagePerGbMonth: 0.023,
    egressPerGb: 0.09,
    currency: 'USD',
  },
  {
    id: 'aws-eu-west-1',
    cloud: 'AWS',
    region: 'eu-west-1',
    name: 'Ireland',
    computePerHour: 0.111,
    storagePerGbMonth: 0.024,
    egressPerGb: 0.114,
    currency: 'USD',
  },
  {
    id: 'aws-ap-south-1',
    cloud: 'AWS',
    region: 'ap-south-1',
    name: 'Mumbai',
    computePerHour: 0.118,
    storagePerGbMonth: 0.025,
    egressPerGb: 0.114,
    currency: 'USD',
  },
  // GCP on-demand (approx. e2-standard-2 + standard storage + egress tier 1)
  {
    id: 'gcp-us-central1',
    cloud: 'GCP',
    region: 'us-central1',
    name: 'Iowa',
    computePerHour: 0.094,
    storagePerGbMonth: 0.02,
    egressPerGb: 0.12,
    currency: 'USD',
  },
  {
    id: 'gcp-europe-west1',
    cloud: 'GCP',
    region: 'europe-west1',
    name: 'Belgium',
    computePerHour: 0.104,
    storagePerGbMonth: 0.0205,
    egressPerGb: 0.14,
    currency: 'USD',
  },
  {
    id: 'gcp-asia-south1',
    cloud: 'GCP',
    region: 'asia-south1',
    name: 'Mumbai',
    computePerHour: 0.122,
    storagePerGbMonth: 0.021,
    egressPerGb: 0.14,
    currency: 'USD',
  },
  {
    id: 'gcp-australia-southeast1',
    cloud: 'GCP',
    region: 'australia-southeast1',
    name: 'Sydney',
    computePerHour: 0.146,
    storagePerGbMonth: 0.022,
    egressPerGb: 0.19,
    currency: 'USD',
  },
  // Azure pay-as-you-go (approx. D2s v5 + hot blob storage + egress tier 1)
  {
    id: 'azure-eastus',
    cloud: 'Azure',
    region: 'eastus',
    name: 'East US',
    computePerHour: 0.096,
    storagePerGbMonth: 0.02,
    egressPerGb: 0.087,
    currency: 'USD',
  },
  {
    id: 'azure-westeurope',
    cloud: 'Azure',
    region: 'westeurope',
    name: 'West Europe',
    computePerHour: 0.116,
    storagePerGbMonth: 0.021,
    egressPerGb: 0.12,
    currency: 'USD',
  },
  {
    id: 'azure-southeastasia',
    cloud: 'Azure',
    region: 'southeastasia',
    name: 'Singapore',
    computePerHour: 0.124,
    storagePerGbMonth: 0.022,
    egressPerGb: 0.12,
    currency: 'USD',
  },
  {
    id: 'azure-centralindia',
    cloud: 'Azure',
    region: 'centralindia',
    name: 'Central India',
    computePerHour: 0.112,
    storagePerGbMonth: 0.0215,
    egressPerGb: 0.12,
    currency: 'USD',
  },
];

const currencyValue = (value: number, currency = 'USD') => `${currency} ${value.toFixed(2)}`;

const defaultUsage: UsageModel = {
  instanceCount: 4,
  hoursPerMonth: 730,
  storageGb: 1000,
  egressGb: 250,
};

const FilterPill = ({
  label,
  value,
  active,
  onSelect,
}: {
  label: string;
  value: CloudKey;
  active: boolean;
  onSelect: (value: CloudKey) => void;
}) => (
  <button
    onClick={() => onSelect(value)}
    className={`flex items-center gap-2 px-3 py-1.5 text-xs sm:text-sm font-medium rounded-full border transition-colors ${
      active
        ? 'border-primary-600 bg-primary-50 text-primary-700 dark:bg-primary-900/30 dark:text-primary-200'
        : 'border-gray-200 text-gray-600 hover:text-gray-900 hover:border-primary-200 dark:border-gray-800 dark:text-gray-400 dark:hover:text-gray-100'
    }`}
  >
    {label}
  </button>
);

const UsageInput = ({
  label,
  help,
  value,
  min,
  max,
  step,
  onChange,
}: {
  label: string;
  help: string;
  value: number;
  min: number;
  max: number;
  step: number;
  onChange: (next: number) => void;
}) => (
  <div className="space-y-2">
    <div className="flex items-center justify-between">
      <span className="text-sm font-medium text-gray-800 dark:text-gray-100">{label}</span>
      <span className="text-xs text-gray-500 dark:text-gray-400">{help}</span>
    </div>
    <input
      type="range"
      min={min}
      max={max}
      step={step}
      value={value}
      onChange={(e) => onChange(Number(e.target.value))}
      className="w-full accent-primary-600"
    />
    <input
      type="number"
      min={min}
      max={max}
      step={step}
      value={value}
      onChange={(e) => onChange(Number(e.target.value) || 0)}
      className="w-full rounded-lg border border-gray-200 dark:border-gray-700 bg-white dark:bg-gray-900 px-3 py-2 text-sm text-gray-900 dark:text-gray-100 focus:outline-none focus:ring-2 focus:ring-primary-500"
    />
  </div>
);

export const RegionCostExplorer = () => {
  const [cloudFilter, setCloudFilter] = useState<CloudKey>('all');
  const [usage, setUsage] = useState<UsageModel>(defaultUsage);
  const [sortKey, setSortKey] = useState<SortKey>('totalCost');
  const [pricingCatalog, setPricingCatalog] = useState<RegionPricing[]>(fallbackPricingCatalog);
  const [loading, setLoading] = useState(false);
  const [lastUpdated, setLastUpdated] = useState<Date | null>(null);
  const [apiStatus, setApiStatus] = useState<string>('');

  const fetchPricing = async () => {
    setLoading(true);
    try {
      const [awsRes, gcpRes, azureRes] = await Promise.allSettled([
        fetch(`${API_BASE}/pricing/aws`).then(r => r.json()),
        fetch(`${API_BASE}/pricing/gcp`).then(r => r.json()),
        fetch(`${API_BASE}/pricing/azure`).then(r => r.json()),
      ]);

      const newCatalog: RegionPricing[] = [];
      const statuses: string[] = [];

      // Process AWS
      if (awsRes.status === 'fulfilled' && awsRes.value?.regions) {
        const awsData = awsRes.value as PricingApiResponse;
        awsData.regions.forEach((r: ApiRegionPrice) => {
          newCatalog.push({
            id: `aws-${r.region}`,
            cloud: 'AWS',
            region: r.region,
            name: r.name,
            computePerHour: r.computePerHour,
            storagePerGbMonth: r.storagePerGbMonth,
            egressPerGb: r.egressPerGb,
            currency: r.currency,
          });
        });
        statuses.push(`AWS: ${awsData.status}`);
      }

      // Process GCP
      if (gcpRes.status === 'fulfilled' && gcpRes.value?.regions) {
        const gcpData = gcpRes.value as PricingApiResponse;
        gcpData.regions.forEach((r: ApiRegionPrice) => {
          newCatalog.push({
            id: `gcp-${r.region}`,
            cloud: 'GCP',
            region: r.region,
            name: r.name,
            computePerHour: r.computePerHour,
            storagePerGbMonth: r.storagePerGbMonth,
            egressPerGb: r.egressPerGb,
            currency: r.currency,
          });
        });
        statuses.push(`GCP: ${gcpData.status}`);
      }

      // Process Azure
      if (azureRes.status === 'fulfilled' && azureRes.value?.regions) {
        const azureData = azureRes.value as PricingApiResponse;
        azureData.regions.forEach((r: ApiRegionPrice) => {
          newCatalog.push({
            id: `azure-${r.region}`,
            cloud: 'Azure',
            region: r.region,
            name: r.name,
            computePerHour: r.computePerHour,
            storagePerGbMonth: r.storagePerGbMonth,
            egressPerGb: r.egressPerGb,
            currency: r.currency,
          });
        });
        statuses.push(`Azure: ${azureData.status}`);
      }

      if (newCatalog.length > 0) {
        setPricingCatalog(newCatalog);
        setLastUpdated(new Date());
        setApiStatus(statuses.join(' | '));
      }
    } catch (error) {
      console.error('Failed to fetch pricing:', error);
      setApiStatus('Using fallback static pricing');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchPricing();
  }, []);

  const computed = useMemo<ComputedRegion[]>(() => {
    const filtered = pricingCatalog.filter((item) =>
      cloudFilter === 'all' ? true : item.cloud.toLowerCase() === cloudFilter
    );

    return filtered
      .map((item) => {
        const computeCost = item.computePerHour * usage.instanceCount * usage.hoursPerMonth;
        const storageCost = item.storagePerGbMonth * usage.storageGb;
        const egressCost = item.egressPerGb * usage.egressGb;
        const totalCost = computeCost + storageCost + egressCost;
        return { ...item, computeCost, storageCost, egressCost, totalCost };
      })
      .sort((a, b) => a[sortKey] - b[sortKey]);
  }, [cloudFilter, usage, sortKey]);

  const chartData = useMemo(
    () =>
      computed.slice(0, 8).map((item) => ({
        name: `${item.cloud} ${item.region}`,
        total: Number(item.totalCost.toFixed(2)),
        egress: Number(item.egressCost.toFixed(2)),
      })),
    [computed]
  );

  const topPick = computed[0];
  const highWater = computed[computed.length - 1];

  return (
    <div className="space-y-4">
      <div className="flex items-center justify-between flex-wrap gap-3">
        <div className="flex items-center gap-3">
          <div className="p-2 bg-primary-600 rounded-lg">
            <Globe2 className="w-5 h-5 text-white" />
          </div>
          <div>
            <h3 className="text-xl font-semibold text-gray-900 dark:text-white">
              Region price explorer 
            </h3>
            {apiStatus && (
              <p className="text-xs text-gray-500 dark:text-gray-400">
                {apiStatus} {lastUpdated && `• Updated ${lastUpdated.toLocaleTimeString()}`}
              </p>
            )}
          </div>
        </div>
        <button
          onClick={fetchPricing}
          disabled={loading}
          className="flex items-center gap-2 px-3 py-2 text-sm font-medium rounded-lg border border-gray-200 dark:border-gray-700 hover:bg-gray-50 dark:hover:bg-gray-800 transition-colors disabled:opacity-50"
        >
          {loading ? (
            <Loader2 className="w-4 h-4 animate-spin" />
          ) : (
            <RefreshCw className="w-4 h-4" />
          )}
          <span>Refresh prices</span>
        </button>
      </div>

      <div className="bg-white dark:bg-gray-800 rounded-xl border border-gray-200 dark:border-gray-700 shadow-sm p-4 sm:p-5 space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex items-center gap-2 text-sm text-gray-700 dark:text-gray-200">
            <Calculator className="w-4 h-4 text-primary-600" />
            <span>Tune usage, compare regions.</span>
          </div>
          <div className="flex items-center gap-2">
            <FilterPill
              label="All clouds"
              value="all"
              active={cloudFilter === 'all'}
              onSelect={setCloudFilter}
            />
            <FilterPill
              label="AWS"
              value="aws"
              active={cloudFilter === 'aws'}
              onSelect={setCloudFilter}
            />
            <FilterPill
              label="GCP"
              value="gcp"
              active={cloudFilter === 'gcp'}
              onSelect={setCloudFilter}
            />
            <FilterPill
              label="Azure"
              value="azure"
              active={cloudFilter === 'azure'}
              onSelect={setCloudFilter}
            />
          </div>
        </div>

        <div className="grid grid-cols-1 lg:grid-cols-3 gap-4">
          <div className="lg:col-span-2 grid grid-cols-1 md:grid-cols-2 gap-4">
            <UsageInput
              label="Instances"
              help="Count of 2 vCPU nodes"
              value={usage.instanceCount}
              min={1}
              max={50}
              step={1}
              onChange={(next) => setUsage((prev) => ({ ...prev, instanceCount: Math.max(1, next) }))}
            />
            <UsageInput
              label="Hours / month"
              help="Per node, typical 730"
              value={usage.hoursPerMonth}
              min={100}
              max={750}
              step={10}
              onChange={(next) => setUsage((prev) => ({ ...prev, hoursPerMonth: Math.max(1, next) }))}
            />
            <UsageInput
              label="Storage (GB)"
              help="Hot object or block"
              value={usage.storageGb}
              min={50}
              max={10000}
              step={50}
              onChange={(next) => setUsage((prev) => ({ ...prev, storageGb: Math.max(0, next) }))}
            />
            <UsageInput
              label="Egress (GB)"
              help="Tier-1 data transfer"
              value={usage.egressGb}
              min={50}
              max={5000}
              step={50}
              onChange={(next) => setUsage((prev) => ({ ...prev, egressGb: Math.max(0, next) }))}
            />
          </div>

          <div className="bg-gray-50 dark:bg-gray-900/50 rounded-lg border border-gray-200 dark:border-gray-700 p-4 space-y-3">
            <div className="flex items-center gap-2 text-sm font-semibold text-gray-800 dark:text-gray-100">
              <SlidersHorizontal className="w-4 h-4 text-primary-600" />
              <span>Sort by</span>
            </div>
            <div className="grid grid-cols-3 gap-2">
              {(
                [
                  { key: 'totalCost', label: 'Total' },
                  { key: 'computeCost', label: 'Compute' },
                  { key: 'egressCost', label: 'Egress' },
                ] satisfies { key: SortKey; label: string }[]
              ).map((option) => (
                <button
                  key={option.key}
                  onClick={() => setSortKey(option.key)}
                  className={`px-3 py-2 rounded-md border text-xs font-medium transition-colors ${
                    sortKey === option.key
                      ? 'border-primary-600 bg-primary-50 text-primary-700 dark:bg-primary-900/30 dark:text-primary-200'
                      : 'border-gray-200 text-gray-700 hover:border-primary-200 dark:border-gray-700 dark:text-gray-300 dark:hover:text-gray-100'
                  }`}
                >
                  {option.label}
                </button>
              ))}
            </div>
          </div>
        </div>
      </div>

      {topPick && (
        <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
          <div className="bg-emerald-50 dark:bg-emerald-900/10 border border-emerald-200 dark:border-emerald-800 rounded-xl p-4 space-y-2">
            <div className="flex items-center gap-2 text-emerald-700 dark:text-emerald-200 text-sm font-semibold">
              <TrendingDown className="w-4 h-4" />
              <span>Best price</span>
            </div>
            <div className="flex items-center gap-3">
              <div className="p-2 bg-white dark:bg-emerald-950/40 rounded-lg border border-emerald-200/70 dark:border-emerald-800">
                <MapPin className="w-5 h-5 text-emerald-700 dark:text-emerald-200" />
              </div>
              <div>
                <p className="text-xs uppercase tracking-wide text-emerald-700 dark:text-emerald-200 font-semibold">
                  {topPick.cloud} · {topPick.region}
                </p>
                <p className="text-lg font-bold text-gray-900 dark:text-white">{topPick.name}</p>
                <p className="text-sm text-gray-600 dark:text-gray-300">
                  {currencyValue(topPick.totalCost, topPick.currency)} / month
                </p>
              </div>
            </div>
            <div className="grid grid-cols-3 gap-3 text-xs text-gray-700 dark:text-gray-300">
              <div>
                <p className="font-semibold">Compute</p>
                <p>{currencyValue(topPick.computeCost, topPick.currency)}</p>
              </div>
              <div>
                <p className="font-semibold">Storage</p>
                <p>{currencyValue(topPick.storageCost, topPick.currency)}</p>
              </div>
              <div>
                <p className="font-semibold">Egress</p>
                <p>{currencyValue(topPick.egressCost, topPick.currency)}</p>
              </div>
            </div>
          </div>

          {highWater && (
            <div className="bg-amber-50 dark:bg-amber-900/10 border border-amber-200 dark:border-amber-800 rounded-xl p-4 space-y-2">
              <div className="flex items-center gap-2 text-amber-700 dark:text-amber-200 text-sm font-semibold">
                <ArrowUpRight className="w-4 h-4" />
                <span>Highest for this profile</span>
              </div>
              <div className="flex items-center gap-3">
                <div className="p-2 bg-white dark:bg-amber-950/40 rounded-lg border border-amber-200/70 dark:border-amber-800">
                  <MapPin className="w-5 h-5 text-amber-700 dark:text-amber-200" />
                </div>
                <div>
                  <p className="text-xs uppercase tracking-wide text-amber-700 dark:text-amber-200 font-semibold">
                    {highWater.cloud} · {highWater.region}
                  </p>
                  <p className="text-lg font-bold text-gray-900 dark:text-white">{highWater.name}</p>
                  <p className="text-sm text-gray-600 dark:text-gray-300">
                    {currencyValue(highWater.totalCost, highWater.currency)} / month
                  </p>
                </div>
              </div>
              <div className="grid grid-cols-3 gap-3 text-xs text-gray-700 dark:text-gray-300">
                <div>
                  <p className="font-semibold">Compute</p>
                  <p>{currencyValue(highWater.computeCost, highWater.currency)}</p>
                </div>
                <div>
                  <p className="font-semibold">Storage</p>
                  <p>{currencyValue(highWater.storageCost, highWater.currency)}</p>
                </div>
                <div>
                  <p className="font-semibold">Egress</p>
                  <p>{currencyValue(highWater.egressCost, highWater.currency)}</p>
                </div>
              </div>
            </div>
          )}
        </div>
      )}

      <div className="grid grid-cols-1 lg:grid-cols-3 gap-4">
        <div className="lg:col-span-2 bg-white dark:bg-gray-800 border border-gray-200 dark:border-gray-700 rounded-xl p-4">
          <div className="flex items-center gap-2 mb-3">
            <Globe2 className="w-4 h-4 text-primary-600" />
            <p className="text-sm font-semibold text-gray-800 dark:text-gray-100">Cheapest regions for this mix</p>
          </div>
          <ResponsiveContainer width="100%" height={320}>
            <BarChart data={chartData} margin={{ left: -20 }}>
              <CartesianGrid strokeDasharray="3 3" />
              <XAxis dataKey="name" tick={{ fontSize: 12 }} height={60} interval={0} angle={-20} textAnchor="end" />
              <YAxis />
              <Tooltip formatter={(value: number) => currencyValue(Number(value))} />
              <Bar dataKey="total" fill="#0ea5e9" name="Total" />
              <Bar dataKey="egress" fill="#f97316" name="Egress share" />
            </BarChart>
          </ResponsiveContainer>
        </div>

        <div className="bg-white dark:bg-gray-800 border border-gray-200 dark:border-gray-700 rounded-xl p-4 space-y-3">
          <div className="flex items-center gap-2">
            <Calculator className="w-4 h-4 text-primary-600" />
            <p className="text-sm font-semibold text-gray-800 dark:text-gray-100">Live pricing sources</p>
          </div>
          <div className="text-sm text-gray-600 dark:text-gray-300 space-y-2">
            <p>Prices fetched from official cloud APIs:</p>
            <ul className="list-disc pl-4 space-y-1">
              <li><strong>AWS:</strong> Price List Bulk API (m6i.large + S3 Standard)</li>
              <li><strong>GCP:</strong> Cloud Billing Catalog API (n1-standard + PD)</li>
              <li><strong>Azure:</strong> Retail Prices API (D2s_v3 + Standard SSD)</li>
            </ul>
            <p className="text-xs text-gray-500 dark:text-gray-400 mt-2">
              Prices are on-demand rates, cached for 12 hours.
            </p>
          </div>
        </div>
      </div>

      <div className="bg-white dark:bg-gray-800 rounded-xl border border-gray-200 dark:border-gray-700 overflow-hidden">
        <div className="px-4 sm:px-6 py-3 border-b border-gray-200 dark:border-gray-700 flex items-center justify-between">
          <div className="flex items-center gap-2">
            <MapPin className="w-4 h-4 text-primary-600" />
            <p className="text-sm font-semibold text-gray-800 dark:text-gray-100">
              Region-by-region breakdown (sorted)
            </p>
          </div>
          <p className="text-xs text-gray-500 dark:text-gray-400">
            Showing {computed.length} regions · currency: USD
          </p>
        </div>
        <div className="overflow-x-auto">
          <table className="min-w-full divide-y divide-gray-200 dark:divide-gray-700 text-sm">
            <thead className="bg-gray-50 dark:bg-gray-900/50">
              <tr>
                <th className="px-4 py-3 text-left font-semibold text-gray-700 dark:text-gray-200">Cloud</th>
                <th className="px-4 py-3 text-left font-semibold text-gray-700 dark:text-gray-200">Region</th>
                <th className="px-4 py-3 text-left font-semibold text-gray-700 dark:text-gray-200">Compute</th>
                <th className="px-4 py-3 text-left font-semibold text-gray-700 dark:text-gray-200">Storage</th>
                <th className="px-4 py-3 text-left font-semibold text-gray-700 dark:text-gray-200">Egress</th>
                <th className="px-4 py-3 text-left font-semibold text-gray-700 dark:text-gray-200">Total</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-gray-200 dark:divide-gray-800">
              {computed.map((item) => (
                <tr key={item.id} className="hover:bg-gray-50 dark:hover:bg-gray-900/60">
                  <td className="px-4 py-3 text-gray-900 dark:text-gray-100 font-medium">{item.cloud}</td>
                  <td className="px-4 py-3 text-gray-700 dark:text-gray-300">
                    <div className="flex flex-col">
                      <span className="font-semibold">{item.name}</span>
                      <span className="text-xs text-gray-500 dark:text-gray-400">{item.region}</span>
                    </div>
                  </td>
                  <td className="px-4 py-3 text-gray-700 dark:text-gray-300">
                    {currencyValue(item.computeCost, item.currency)}
                  </td>
                  <td className="px-4 py-3 text-gray-700 dark:text-gray-300">
                    {currencyValue(item.storageCost, item.currency)}
                  </td>
                  <td className="px-4 py-3 text-gray-700 dark:text-gray-300">
                    {currencyValue(item.egressCost, item.currency)}
                  </td>
                  <td className="px-4 py-3 font-semibold text-gray-900 dark:text-white">
                    {currencyValue(item.totalCost, item.currency)}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
};
