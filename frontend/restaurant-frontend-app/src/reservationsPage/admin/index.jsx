import GreenHeaderPageTemplate from "../GreenHeaderPageTemplate";
import AdminFilters from "./AdminFilters";
import { useState } from "react";
import ReportTable from "./ReportTable";
import SortDropdown from "../../locationPage/SortDropdown";
import { useDownloadAdminReport, useUpdateStaticMenu } from "../api";

const DOWNLOAD_PARAMS = [
  { value: 'PDF', label: 'Download in PDF' },
  { value: 'EXCEL', label: 'Download in Excel' },
  { value: 'CSV', label: 'Download in CSV' },
];

const AdminReportsPage = () => {
  const [params, setParams] = useState(null);

  const downloadMutation = useDownloadAdminReport();
  const { mutate: updateMenu, isPending } = useUpdateStaticMenu();

  const handleDownload = (format) => {
    if (!params) return;

    const payload = {
      ...params,
      exportFormat: format
    };

    downloadMutation.mutate(payload, {
      onSuccess: (response) => {
        const fileUrl = response?.reportUrl || response;

        if (typeof fileUrl === 'string') {
          const link = document.createElement('a');
          link.href = fileUrl;

          link.setAttribute('download', `report_${format.toLowerCase()}`);

          document.body.appendChild(link);
          link.click();

          document.body.removeChild(link);
        } else {
          console.error('URL has not found on response: ', response);
        }
      },
      onError: (error) => {
        console.error('Error downloading report: ', error);
      }
    });
  };

  return (
    <GreenHeaderPageTemplate>
      <div className='w-full max-w-[1360px] mx-auto mt-10'>
        <AdminFilters setParams={setParams}/>
        <ReportTable params={params}/>
        <div className='flex items-center justify-between mt-5'>
          <button
            className={`flex items-center justify-center w-[137px] px-3 py-1 rounded-[8px] text-button bg-neutral-0 border
            ${isPending ? ' border-neutral-200 text-neutral-400' : 'border-green-200 hover:bg-green-100 text-green-200'}`}
            disabled={isPending}
            onClick={() => updateMenu()}
          >
            Update Menu
          </button>

          {params && (
            <div className='w-[144px] justify-self-end'>
              <SortDropdown
                width='w-full'
                options={DOWNLOAD_PARAMS}
                forAdmin={true}
                onChange={handleDownload}
              />
            </div>
          )}
        </div>
      </div>
    </GreenHeaderPageTemplate>
  );
};

export default AdminReportsPage;
