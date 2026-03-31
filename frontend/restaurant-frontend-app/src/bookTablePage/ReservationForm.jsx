import {useState} from "react";
import {useSelectOptions} from "./api";
import DropDownSelect from "./inputs/DropDownSelect";
import DatePickerInput from "./inputs/DatePickerInput";
import TimeSelectInput from "./inputs/TimeSelectInput";
import GuestsInput from "./inputs/GuestsInput";
import { getAvailableTimeSlots } from "./index";

const ReservationForm = ({initialFilters, onSearch}) => {
  const [openDropdown, setOpenDropdown] = useState(null);
  const {data: options, isLoading, isError} = useSelectOptions();

  const [localFilters, setLocalFilters] = useState({
    date: initialFilters.date,
    locationId: initialFilters.locationId,
    time: initialFilters.time,
    guests: initialFilters.guests,
  });

  const availableTimeSlots = getAvailableTimeSlots(localFilters.date);

  const toggleDropdown = (id) => {
    setOpenDropdown(prev => (prev === id ? null : id));
  };

  const handleDateChange = (date) => {
    const newSlots = getAvailableTimeSlots(date);
    let newTime = localFilters.time;

    if (!newSlots.includes(newTime)) {
      newTime = newSlots.length > 0 ? newSlots[0] : '';
    }

    setLocalFilters(prev => ({...prev, date, time: newTime}));
    setOpenDropdown(null);
  };

  const handleSearchClick = () => {
    const finalParams = {};
    if (localFilters.date) finalParams.date = localFilters.date;
    if (localFilters.locationId) finalParams.locationId = localFilters.locationId;
    if (localFilters.time) finalParams.time = localFilters.time;
    if (localFilters.guests) finalParams.guests = localFilters.guests;
    onSearch(finalParams);
  };

  return (
    <div className='w-full h-[56px] flex gap-4 rounded-[8px]'>
      <DropDownSelect
        value={localFilters.locationId}
        onChange={(id) => setLocalFilters(prev => ({...prev, locationId: id}))}
        options={options}
        isLoading={isLoading}
        isError={isError}
        isOpen={openDropdown === 'location'}
        onToggle={() => toggleDropdown('location')}
      />

      <DatePickerInput
        value={localFilters.date}
        onChange={handleDateChange}
        isOpen={openDropdown === 'date'}
        onToggle={() => toggleDropdown('date')}
        onClose={() => setOpenDropdown(null)}
      />

      <TimeSelectInput
        value={localFilters.time}
        onChange={(time) => setLocalFilters(prev => ({...prev, time}))}
        isOpen={openDropdown === 'time'}
        onToggle={() => toggleDropdown('time')}
        availableTimeSlots={availableTimeSlots}
        isWorkable={true}
      />

      <GuestsInput
        value={localFilters.guests}
        onChange={(guests) => setLocalFilters(prev => ({...prev, guests}))}
      />

      <button
        type="button"
        onClick={handleSearchClick}
        className='flex-1 rounded-[8px] py-2 px-4 bg-green-200 text-neutral-0 text-button hover:bg-green-300'
      >
        Find a Table
      </button>
    </div>
  );
};

export default ReservationForm;
