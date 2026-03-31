import { useState } from 'react';
import DropDownSelect from "../../bookTablePage/inputs/DropDownSelect";
import { useSelectOptions } from "../../bookTablePage/api";
import DateRangeSelect from "./DateRangeSelect";

const REPORT_TYPES = [
  { id: 'STAFF_PERFORMANCE', label: 'Staff performance' },
  { id: 'LOCATION_COMPARISON', label: 'Location Comparison' }
];

const AdminFilters = ({ setParams }) => {
  const [formData, setFormData] = useState({
    reportType: null,
    period: null,
    location: null,
  });

  const [openDropdown, setOpenDropdown] = useState(null);

  const { data: locationsData, isLoading: isLocationsLoading, isError: isLocationsError } = useSelectOptions();

  const locationOptions = locationsData?.map(loc => ({
    id: loc.id,
    label: loc.address
  })) || [];

  locationOptions.unshift({
    id: 'ALL',
    label: 'All locations'
  });

  const isGenerateButtonDisabled = !formData.reportType || !formData.location || !formData.period;

  const handleToggle = (dropdownName) => {
    setOpenDropdown(prev => prev === dropdownName ? null : dropdownName);
  };

  const handleFilterChange = (field, value) => {
    setFormData(prev => ({
      ...prev,
      [field]: value
    }));
  };

  const handeSubmit = () => {
    const params = {
      reportType: formData.reportType,
      locationId: formData.location,
      startDate: formData.period?.start,
      endDate: formData.period?.end,
    };

    setParams(params);
  };

  return (
    <div className='w-full flex items-center justify-between gap-4'>
      <DropDownSelect
        isAdminPanelFilter={true}
        notShowLocationIcon={true}
        isForm={true}
        options={REPORT_TYPES}
        value={formData.reportType}
        onChange={(value) => handleFilterChange('reportType', value)}
        isOpen={openDropdown === 'reportType'}
        onToggle={() => handleToggle('reportType')}
        placeholder="Select report type"
      />

      <DateRangeSelect
        value={formData.period}
        onChange={(value) => handleFilterChange('period', value)}
        isOpen={openDropdown === 'period'}
        onToggle={() => handleToggle('period')}
        placeholder="Select period"
      />

      <DropDownSelect
        isAdminPanelFilter={true}
        notShowLocationIcon={true}
        isForm={true}
        options={locationOptions}
        value={formData.location}
        onChange={(value) => handleFilterChange('location', value)}
        isOpen={openDropdown === 'location'}
        onToggle={() => handleToggle('location')}
        isLoading={isLocationsLoading}
        isError={isLocationsError}
        placeholder="Select location"
      />

      <button
        className={`w-full h-[56px] text-button text-neutral-0 py-2 px-4 rounded-[8px] ${isGenerateButtonDisabled ? 'bg-neutral-400' : 'bg-green-200 hover:bg-green-300'}`}
        onClick={handeSubmit}
        disabled={isGenerateButtonDisabled}
      >
        Generate Report
      </button>
    </div>
  );
};

export default AdminFilters;
