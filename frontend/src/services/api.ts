import axios from 'axios';

const API_BASE_URL = import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080/api';

const api = axios.create({
  baseURL: API_BASE_URL,
  headers: {
    'Content-Type': 'application/json',
  },
});

export interface CostTimeSeriesPoint {
  date: string;
  amount: number;
  currency: string;
}

export interface CostBreakdownItem {
  name: string;
  amount: number;
  currency: string;
}

export interface CostSummary {
  cloud: string;
  periodStart?: string;
  periodEnd?: string;
  totalAmount?: number;
  forecastAmount?: number;
  dailyAverage?: number;
  currency?: string;
  dailyCosts?: CostTimeSeriesPoint[];
  topServices?: CostBreakdownItem[];
  topProjects?: CostBreakdownItem[];
  status?: string;
}

export interface CostResponse {
  providers: CostSummary[];
  generatedAt: string;
}

export interface CloudMetric {
  metricType: string;
  value: number;
  labels: Record<string, string>;
  timestamp: string;
  unit: string;
}

export interface MetricsResponse {
  metrics: CloudMetric[];
  totalCount: number;
  timestamp: string;
  groupedByType?: Record<string, CloudMetric[]>;
}

export interface RegionPrice {
  cloud: string;
  region: string;
  name: string;
  computePerHour: number;
  storagePerGbMonth: number;
  egressPerGb: number;
  currency: string;
}

export interface RegionPricingResponse {
  regions: RegionPrice[];
  generatedAt: string;
  status?: string;
  message?: string;
}

export interface GcpInstanceDisk {
  deviceName: string;
  boot: boolean;
  autoDelete: boolean;
  interfaceType: string;
  sizeGb?: number;
  type: string;
}

export interface GcpInstanceDetails {
  id: string;
  name: string;
  zone: string;
  status: string;
  machineType: string;
  machineFamily: string;
  creationTimestamp: string;
  internalIp?: string;
  externalIp?: string;
  labels: Record<string, string>;
  disks: GcpInstanceDisk[];
  collectedAt: string;
}

export interface GcpInstanceDetailsResponse {
  instances: GcpInstanceDetails[];
  totalCount: number;
  timestamp: string;
}

export interface GcpDiskDetails {
  id: string;
  name: string;
  zone: string;
  type: string;
  sizeGb: number;
  status: string;
  users: string[];
  labels: Record<string, string>;
  collectedAt: string;
}

export interface GcpDiskDetailsResponse {
  disks: GcpDiskDetails[];
  totalCount: number;
  timestamp: string;
}

export interface GcpNetworkDetails {
  id: string;
  name: string;
  description?: string;
  selfLink?: string;
  projectId: string;
  subnetworks: string[];
  autoCreateSubnetworks: boolean;
  labels: Record<string, string>;
  collectedAt: string;
}

export interface GcpNetworkDetailsResponse {
  networks: GcpNetworkDetails[];
  totalCount: number;
  timestamp: string;
}

export interface AzureInstanceDetails {
  id: string;
  name: string;
  region: string;
  resourceGroup: string;
  size: string;
  powerState: string;
  privateIp?: string;
  publicIp?: string;
  tags: Record<string, string>;
  diskIds: string[];
  collectedAt: string;
}

export interface AzureDiskDetails {
  id: string;
  name: string;
  region: string;
  resourceGroup: string;
  type: string;
  sizeGb: number | null;
  tags: Record<string, string>;
  collectedAt: string;
}

export interface AzureInstanceDetailsResponse {
  instances: AzureInstanceDetails[];
  totalCount: number;
  timestamp: string;
}

export interface AzureDiskDetailsResponse {
  disks: AzureDiskDetails[];
  totalCount: number;
  timestamp: string;
}

export interface DatabaseInstanceDetails {
  id: string;
  name: string;
  region: string;
  engine: string;
  engineVersion: string;
  status: string;
  tier: string;
  connectionName?: string;
  primaryIpAddress?: string;
  labels: Record<string, string>;
  cloudProvider: string;
  collectedAt: string;
}

export interface DatabaseInstanceDetailsResponse {
  instances: DatabaseInstanceDetails[];
  totalCount: number;
  timestamp: string;
}

export const metricsApi = {
  getAllMetrics: async (): Promise<MetricsResponse> => {
    const response = await api.get<MetricsResponse>('/metrics/all');
    return response.data;
  },

  getGcpMetrics: async (): Promise<MetricsResponse> => {
    const response = await api.get<MetricsResponse>('/metrics/gcp');
    return response.data;
  },

  getAzureMetrics: async (): Promise<MetricsResponse> => {
    const response = await api.get<MetricsResponse>('/metrics/azure');
    return response.data;
  },

  getGcpComputeMetrics: async (): Promise<MetricsResponse> => {
    const response = await api.get<MetricsResponse>('/metrics/gcp/compute');
    return response.data;
  },

  getGcpInstanceDetails: async (): Promise<GcpInstanceDetailsResponse> => {
    const response = await api.get<GcpInstanceDetailsResponse>('/metrics/gcp/compute/instances');
    return response.data;
  },

  getGcpDiskDetails: async (): Promise<GcpDiskDetailsResponse> => {
    const response = await api.get<GcpDiskDetailsResponse>('/metrics/gcp/storage/disks');
    return response.data;
  },

  getGcpNetworkDetails: async (): Promise<GcpNetworkDetailsResponse> => {
    const response = await api.get<GcpNetworkDetailsResponse>('/metrics/gcp/network/details');
    return response.data;
  },

  getAzureInstanceDetails: async (): Promise<AzureInstanceDetailsResponse> => {
    const response = await api.get<AzureInstanceDetailsResponse>('/metrics/azure/compute/instances');
    return response.data;
  },

  getAzureDiskDetails: async (): Promise<AzureDiskDetailsResponse> => {
    const response = await api.get<AzureDiskDetailsResponse>('/metrics/azure/storage/disks');
    return response.data;
  },

  getGcpDatabaseDetails: async (): Promise<DatabaseInstanceDetailsResponse> => {
    const response = await api.get<DatabaseInstanceDetailsResponse>('/metrics/gcp/databases/details');
    return response.data;
  },

  getAzureDatabaseInstanceDetails: async (): Promise<DatabaseInstanceDetailsResponse> => {
    const response = await api.get<DatabaseInstanceDetailsResponse>('/metrics/azure/databases/details');
    return response.data;
  },

  getGcpStorageMetrics: async (): Promise<MetricsResponse> => {
    const response = await api.get<MetricsResponse>('/metrics/gcp/storage');
    return response.data;
  },

  getAzureComputeMetrics: async (): Promise<MetricsResponse> => {
    const response = await api.get<MetricsResponse>('/metrics/azure/compute');
    return response.data;
  },

  getAzureStorageMetrics: async (): Promise<MetricsResponse> => {
    const response = await api.get<MetricsResponse>('/metrics/azure/storage');
    return response.data;
  },

  getGcpLoadBalancerMetrics: async (): Promise<MetricsResponse> => {
    const response = await api.get<MetricsResponse>('/metrics/gcp/loadbalancers');
    return response.data;
  },

  getGcpStorageBucketMetrics: async (): Promise<MetricsResponse> => {
    const response = await api.get<MetricsResponse>('/metrics/gcp/storage-buckets');
    return response.data;
  },

  getGcpNetworkMetrics: async (): Promise<MetricsResponse> => {
    const response = await api.get<MetricsResponse>('/metrics/gcp/network');
    return response.data;
  },

  getGcpDatabaseMetrics: async (): Promise<MetricsResponse> => {
    const response = await api.get<MetricsResponse>('/metrics/gcp/databases');
    return response.data;
  },

  getAzureLoadBalancerMetrics: async (): Promise<MetricsResponse> => {
    const response = await api.get<MetricsResponse>('/metrics/azure/loadbalancers');
    return response.data;
  },

  getAzureNetworkMetrics: async (): Promise<MetricsResponse> => {
    const response = await api.get<MetricsResponse>('/metrics/azure/network');
    return response.data;
  },

  getAzureDatabaseMetrics: async (): Promise<MetricsResponse> => {
    const response = await api.get<MetricsResponse>('/metrics/azure/databases');
    return response.data;
  },

  getCostMetrics: async (): Promise<MetricsResponse> => {
    const response = await api.get<MetricsResponse>('/metrics/costs');
    return response.data;
  },

  getCostSummary: async (): Promise<CostResponse> => {
    const response = await api.get<CostResponse>('/metrics/cost/summary');
    return response.data;
  },

  getGcpCost: async (): Promise<CostSummary> => {
    const response = await api.get<CostSummary>('/metrics/cost/gcp');
    return response.data;
  },

  getAzureCost: async (): Promise<CostSummary> => {
    const response = await api.get<CostSummary>('/metrics/cost/azure');
    return response.data;
  },

  getGcpRegionPricing: async (): Promise<RegionPricingResponse> => {
    const response = await api.get<RegionPricingResponse>('/metrics/pricing/gcp');
    return response.data;
  },

  getAzureRegionPricing: async (): Promise<RegionPricingResponse> => {
    const response = await api.get<RegionPricingResponse>('/metrics/pricing/azure');
    return response.data;
  },

  getHealth: async () => {
    const response = await api.get('/metrics/health');
    return response.data;
  },
};
