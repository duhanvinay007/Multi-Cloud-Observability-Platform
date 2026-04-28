import { Cloud, Lock } from 'lucide-react';

export const AwsPlaceholderPage = () => {
  return (
    <div className="space-y-6">
      <div className="bg-white dark:bg-gray-800 rounded-xl shadow-sm border border-gray-200 dark:border-gray-700 p-6 flex items-center gap-3">
        <div className="p-2 bg-amber-500/20 rounded-lg">
          <Cloud className="w-5 h-5 text-amber-500" />
        </div>
        <div>
          <h2 className="text-lg font-semibold text-gray-900 dark:text-white">
            AWS support coming soon...
          </h2>
          <p className="text-sm text-gray-500 dark:text-gray-400">

          </p>
        </div>
      </div>

      <div className="bg-white dark:bg-gray-800 rounded-xl shadow-sm border border-dashed border-gray-300 dark:border-gray-700 p-8 flex flex-col items-center justify-center text-center gap-3">
        <Lock className="w-8 h-8 text-gray-400 dark:text-gray-500" />
        <p className="text-sm text-gray-500 dark:text-gray-400 max-w-md">
          Currently support is for GCP and AZURE but will consider this in future.
        </p>
      </div>
    </div>
  );
};

