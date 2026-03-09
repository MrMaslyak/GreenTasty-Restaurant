import { forwardRef } from 'react';
import DatePicker from 'react-datepicker';
import "react-datepicker/dist/react-datepicker.css";
import { format } from 'date-fns';
import dateIcon from '../icons/date.svg';
import openArrow from '../icons/openArrow.svg';

const CustomDateButton = forwardRef(({ value, onClick, isOpen, onToggle }, ref) => (
  <div
    onClick={onToggle}
    ref={ref}
    className={`relative flex justify-between items-center rounded-[8px] hover:shadow-green-blur border bg-neutral-0 px-6 py-4 w-[240px] cursor-pointer ${
      isOpen ? 'z-30 border-green-200' : 'z-10 border-neutral-200'
    }`}
  >
    <div className='flex items-center gap-2 w-full'>
      <img src={dateIcon} alt="Date" />
      <span className='text-body-bold select-none truncate'>
        {value || 'Date'}
      </span>
    </div>
    <img
      src={openArrow}
      alt="Open dropdown"
      className={`${isOpen ? 'rotate-180' : ''}`}
    />
  </div>
));

const DatePickerInput = ({ value, onChange, isOpen, onToggle, onClose }) => {
  const selectedDate = value ? new Date(value) : null;

  return (
    <div>
      <DatePicker
        selected={selectedDate}
        onChange={(date) => {
          onChange(format(date, 'yyyy-MM-dd'));
        }}
        open={isOpen}
        onClickOutside={onClose}
        minDate={new Date()}
        customInput={<CustomDateButton isOpen={isOpen} onToggle={onToggle} />}
        dateFormat="MMM d, yyyy"
      />
    </div>
  );
};

export default DatePickerInput;
