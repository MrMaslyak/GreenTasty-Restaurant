import DatePickerInput from "../bookTablePage/inputs/DatePickerInput";
import TimeSelectInput from "../bookTablePage/inputs/TimeSelectInput";
import LocationSelect from "../bookTablePage/inputs/LocationSelect";
import zoom from './icons/zoom.svg';

const Filters = () => {
  return (
    <div className='flex items-center justify-center gap-4 w-full'>
      <DatePickerInput isTableFilter={true}/>
      <TimeSelectInput isTableFilter={true} />
      <LocationSelect isTableFilter={true} />
      <button
        className='w-[56px] h-[56px] rounded-[8px] border border-green-200 bg-neutral-0 py-2 px-3 flex items-center justify-center hover:bg-green-100'>
        <img src={zoom} alt="Apply filters" />
      </button>
    </div>
  );
};

export default Filters;
