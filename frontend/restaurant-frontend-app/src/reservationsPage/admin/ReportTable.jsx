import { Popover, Transition } from '@headlessui/react';
import { Fragment, useState } from 'react';
import { useGetAdminReport } from "../api";
import ListLoader from "../../menuPage/ListLoader";

const STAFF_PERFORMANCE_COLUMNS = [
  { key: 'locationName', label: 'Location' },
  { key: 'waiterName', label: 'Waiter' },
  { key: 'waiterEmail', label: "Waiter's e-mail" },
  { key: 'reportPeriodStart', label: 'Report period start' },
  { key: 'reportPeriodEnd', label: 'Report period end' },
  { key: 'workingHours', label: 'Waiter working hours' },
  { key: 'ordersProcessed', label: 'Waiter Orders processed' },
  { key: 'ordersWithFeedback', label: 'Orders with Feedback' },
  { key: 'feedbackPercentage', label: 'Percentage of Orders with Feedback (%)' },
  { key: 'ordersProcessedDelta', label: 'Delta of Waiter Orders processed to previous period in %' },
  { key: 'avgServiceFeedback', label: 'Average Service Feedback Waiter (1 to 5)' },
  { key: 'minServiceFeedback', label: 'Minimum Service Feedback Waiter (1 to 5)' },
  { key: 'avgServiceFeedbackDelta', label: 'Delta of Average Service Feedback Waiter to previous period in %' },
];

const LOCATION_COMPARISON_COLUMNS = [
  { key: 'locationName', label: 'Location' },
  { key: 'reportPeriodStart', label: 'Report period start' },
  { key: 'reportPeriodEnd', label: 'Report period end' },
  { key: 'ordersProcessed', label: 'Orders processed within location' },
  { key: 'ordersProcessedDelta', label: 'Delta of orders processed within location to previous period (in %)' },
  { key: 'avgCuisineFeedback', label: 'Average cuisine Feedback by Restaurant location (1 to 5)' },
  { key: 'minCuisineFeedback', label: 'Minimum cuisine Feedback by Restaurant location (1 to 5)' },
  {
    key: 'avgCuisineFeedbackDelta',
    label: 'Delta of average cuisine Feedback by Restaurant location to previous period (in %)'
  },
  { key: 'revenue', label: 'Revenue for orders within reported period (USD)' },
  { key: 'revenueDelta', label: 'Delta of revenue for orders to previous period %' },
];

const ReportTable = ({ params }) => {
  const { data, isError, isLoading } = useGetAdminReport(params, {
    skip: !params
  });

  if (!params) return null;
  if (isLoading) return <ListLoader height='min-h-[500px]'/>;
  if (isError) return <div className="mt-8 text-red-500">Error loading report data.</div>;

  if (data) {
    const columns = params.reportType === 'STAFF_PERFORMANCE'
      ? STAFF_PERFORMANCE_COLUMNS
      : LOCATION_COMPARISON_COLUMNS;

    return (
      <div className='w-full max-w-[1360px] mx-auto mt-[66px] flex flex-col gap-6'>
        <h2 className='text-h2'>Report</h2>

        <div className="w-full overflow-x-auto border border-neutral-200 rounded-[4px] bg-neutral-0">
          <table className="w-full text-left border-collapse min-w-max table-fixed">
            <thead className="bg-green-100 border-b border-neutral-200">
            <tr>
              {columns.map((col) => (
                <th
                  key={col.key}
                  className="py-2 px-4 text-body-bold align-center w-[200px] relative"
                >
                  <Popover className="relative">
                    {({ open }) => (
                      <>
                        <Popover.Button
                          className="outline-none focus:ring-0 text-left w-full cursor-help"
                          onMouseEnter={({ currentTarget }) => currentTarget.click()}
                          onMouseLeave={({ currentTarget }) => currentTarget.click()}
                        >
                          <div className="line-clamp-2 leading-tight">
                            {col.label}
                          </div>
                        </Popover.Button>

                        <Transition
                          as={Fragment}
                          enter="transition ease-out duration-200"
                          enterFrom="opacity-0 translate-y-1"
                          enterTo="opacity-100 translate-y-0"
                          leave="transition ease-in duration-150"
                          leaveFrom="opacity-100 translate-y-0"
                          leaveTo="opacity-0 translate-y-1"
                        >
                          <Popover.Panel className="absolute z-[100] w-[240px] px-4 mt-3 transform -translate-x-1/2 left-1/2 sm:px-0 pointer-events-none">
                            <div className="overflow-hidden rounded-md shadow-lg ring-1 ring-black ring-opacity-5 bg-white p-3 border border-neutral-200">
                              <p className="text-caption text-neutral-900 whitespace-normal leading-normal">
                                {col.label}
                              </p>
                              <div className="absolute -top-1 left-1/2 -translate-x-1/2 w-2 h-2 bg-white border-l border-t border-neutral-200 rotate-45" />
                            </div>
                          </Popover.Panel>
                        </Transition>
                      </>
                    )}
                  </Popover>
                </th>
              ))}
            </tr>
            </thead>
            <tbody>
            {data.length > 0 ? (
              data.map((row, index) => (
                <tr key={index} className="border-b border-neutral-200 last:border-b-0 hover:bg-neutral-50">
                  {columns.map((col) => (
                    <td key={`${index}-${col.key}`} className="py-2 px-4 text-body align-top">
                      <div className="truncate max-w-[180px]" title={row[col.key]}>
                        {row[col.key] ?? '-'}
                      </div>
                    </td>
                  ))}
                </tr>
              ))
            ) : (
              <tr>
                <td colSpan={columns.length} className="p-8 text-center text-neutral-500">
                  No data available.
                </td>
              </tr>
            )}
            </tbody>
          </table>
        </div>
      </div>
    );
  }
  return null;
};

export default ReportTable;
