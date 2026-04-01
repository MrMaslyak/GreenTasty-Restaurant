import GreenHeaderPageTemplate from "../GreenHeaderPageTemplate";
import AdminFilters from "./AdminFilters";
import { useState } from "react";
import ReportTable from "./ReportTable";
import SortDropdown from "../../locationPage/SortDropdown";
import { useDownloadAdminReport } from "../api";
import { useAlert } from "../../alert/AlertContext";

const DOWNLOAD_PARAMS = [
  { value: 'PDF', label: 'Download in PDF' },
  { value: 'EXCEL', label: 'Download in Excel' },
  { value: 'CSV', label: 'Download in CSV' },
];

const AdminReportsPage = () => {
  const [params, setParams] = useState(null);

  const downloadMutation = useDownloadAdminReport();

  const { showAlert } = useAlert();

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
          showAlert('Report download started successfully!\nCopy of the report has been sent to your email.');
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
        {params && (
          <div className='w-[144px] justify-self-end mt-3'>
            <SortDropdown
              width='w-full'
              options={DOWNLOAD_PARAMS}
              forAdmin={true}
              onChange={handleDownload}
            />
          </div>
        )}
      </div>
    </GreenHeaderPageTemplate>
  );
};

export default AdminReportsPage;
