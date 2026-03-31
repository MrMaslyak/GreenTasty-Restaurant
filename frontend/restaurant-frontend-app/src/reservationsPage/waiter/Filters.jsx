import { useState } from "react";
import DatePickerInput from "../../bookTablePage/inputs/DatePickerInput";
import TimeSelectInput from "../../bookTablePage/inputs/TimeSelectInput";
import DropDownSelect from "../../bookTablePage/inputs/DropDownSelect";
import zoom from '../icons/zoom.svg';
import { getAvailableTimeSlots } from "../../bookTablePage";
import { date } from "zod";

const Filters = ({ filters, setFilters, onApply }) => {
  const [openDropdown, setOpenDropdown] = useState(null);

  const handleToggle = (dropdownName) => {
    setOpenDropdown(prev => prev === dropdownName ? null : dropdownName);
  };

  const updateFilter = (key, value) => {
    setFilters(prev => ({ ...prev, [key]: value }));
  };

  const handleDateChange = (date) => {
    const newSlots = getAvailableTimeSlots(date);
    let newTime = filters.time;

    if (!newSlots.includes(newTime)) {
      newTime = newSlots.length > 0 ? newSlots[0] : '';
    }

    setFilters(prev => ({ ...prev, date, time: newTime }));
    setOpenDropdown(null);
  };

  const availableTimeSlots = getAvailableTimeSlots(filters.date);
  availableTimeSlots.unshift(null);

  const generateTableList = () => {
    let tableList = [];

    tableList.push({
      id: null,
      tableNumber: null,
      label: `Any table`
    });

    for (let i = 1; i < 11; i++) {
      tableList.push({
        id: i,
        tableNumber: i,
        label: `Table ${i}`
      });
    }
    return tableList;
  };

  return (
    <div className='flex items-center justify-center gap-4 w-full'>
      <DatePickerInput
        isTableFilter={true}
        value={filters.date}
        onChange={handleDateChange}
        isOpen={openDropdown === 'date'}
        onToggle={() => handleToggle('date')}
        onClose={() => setOpenDropdown(null)}
      />
      <TimeSelectInput
        isTableFilter={true}
        value={filters.time}
        onChange={(time) => updateFilter('time', time)}
        isOpen={openDropdown === 'time'}
        onToggle={() => handleToggle('time')}
        isWorkable={true}
        availableTimeSlots={availableTimeSlots}
      />
      <DropDownSelect
        notShowLocationIcon={true}
        value={filters.tableNumber}
        onChange={(id) => updateFilter('tableNumber', id)}
        isOpen={openDropdown === 'table'}
        onToggle={() => handleToggle('table')}
        options={generateTableList()}
      />
      <button
        onClick={onApply}
        className='w-[56px] h-[56px] rounded-[8px] border border-green-200 bg-neutral-0 py-2 px-3 flex items-center justify-center hover:bg-green-100'>
        <img src={zoom} alt="Apply filters" />
      </button>
    </div>
  );
};

export default Filters;
