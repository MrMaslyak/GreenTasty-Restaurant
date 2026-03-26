import timeIcon from '../icons/time.svg';
import openArrow from '../icons/openArrow.svg';
import greenTime from "../icons/greenTime24.svg";
import {formatTimeDisplay} from '../formatTimeSlot';

const TimeSelectInput = ({value, onChange, isOpen, onToggle, availableTimeSlots, isForm, isWorkable, isTableFilter}) => {
  return (
    <div
      onClick={onToggle}
      className={`relative flex justify-between items-center rounded-[8px] border bg-neutral-0 px-6 py-4 ${isOpen ? 'z-30 border-green-200' : 'z-10 border-neutral-200'}
      ${isWorkable ? 'hover:shadow-green-blur cursor-pointer' : ''}
      ${isTableFilter ? 'w-[185px]' :
        isForm ? 'w-full' : 'w-[189px]'}`}
    >
      <div className='flex items-center gap-2 w-full'>
        <img src={isForm ? greenTime : timeIcon} alt="Time"/>
        <span className='text-body-bold select-none truncate'>
          {value ? formatTimeDisplay(value) : 'Time'}
        </span>
      </div>

      {isWorkable && <img src={openArrow} alt="Open dropdown" className={`${isOpen ? 'rotate-180' : ''}`}/>}

      {isOpen && (
        <div className='absolute top-full left-[-1px] mt-1 w-[calc(100%+2px)] max-h-[200px] overflow-y-auto bg-neutral-0 rounded-[8px] border border-neutral-200 flex flex-col shadow-lg z-50
          [&::-webkit-scrollbar]:w-1.5
          [&::-webkit-scrollbar-track]:bg-transparent
          [&::-webkit-scrollbar-thumb]:bg-neutral-200
          [&::-webkit-scrollbar-thumb]:rounded-full
          [scrollbar-width:thin]
          [scrollbar-color:theme(colors.neutral.200)_transparent]'>
          {availableTimeSlots?.length > 0 ? (
            availableTimeSlots.map((time) => (
              <button
                type="button"
                key={time}
                className="w-full text-left py-2 px-4 hover:bg-green-100"
                onClick={(e) => {
                  e.stopPropagation();
                  onChange(time);
                  onToggle();
                }}
              >
                <span className='text-body-bold'>{formatTimeDisplay(time)}</span>
              </button>
            ))
          ) : (
            <div className="py-3 px-4 text-center text-neutral-400 text-body">
              No available time for this date
            </div>
          )}
        </div>
      )}
    </div>
  );
};

export default TimeSelectInput;
