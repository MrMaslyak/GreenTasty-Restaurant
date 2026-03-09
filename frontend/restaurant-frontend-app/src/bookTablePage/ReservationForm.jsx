import {useState} from "react";
import {useSelectOptions} from "./api";
import LocationSelect from "./inputs/LocationSelect";
import DatePickerInput from "./inputs/DatePickerInput";
import TimeSelectInput from "./inputs/TimeSelectInput";
import GuestsInput from "./inputs/GuestsInput";

const ReservationForm = ({onSearch}) => {
  const currentDate = new Date().toISOString().split('T')[0];
  const [openDropdown, setOpenDropdown] = useState(null);
  const {data: options, isLoading, isError} = useSelectOptions();

  const [localFilters, setLocalFilters] = useState({
    date: currentDate,
    locationId: null,
    time: '',
    guests: 1,
  });

  const toggleDropdown = (id) => {
    setOpenDropdown(prev => (prev === id ? null : id));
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
      <LocationSelect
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
        onChange={(date) => {
          setLocalFilters(prev => ({...prev, date}));
          setOpenDropdown(null);
        }}
        isOpen={openDropdown === 'date'}
        onToggle={() => toggleDropdown('date')}
        onClose={() => setOpenDropdown(null)}
      />

      <TimeSelectInput
        value={localFilters.time}
        onChange={(time) => setLocalFilters(prev => ({...prev, time}))}
        isOpen={openDropdown === 'time'}
        onToggle={() => toggleDropdown('time')}
        selectedDate={localFilters.date}
      />

      <GuestsInput
        value={localFilters.guests}
        onChange={(guests) => setLocalFilters(prev => ({...prev, guests}))}
      />

      <button
        type="button"
        onClick={handleSearchClick}
        className='flex-1 rounded-[8px] py-2 px-4 bg-green-200 text-neutral-0 text-button'
      >
        Find a Table
      </button>
    </div>
  );
};

export default ReservationForm;
