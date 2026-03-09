import timeIcon from '../icons/time.svg';
import openArrow from '../icons/openArrow.svg';
import { formatTimeDisplay } from '../formatTime';

const TimeSelectInput = ({ value, onChange, isOpen, onToggle, selectedDate }) => {
  const allTimeSlots = [];
  for (let i = 10; i <= 20; i++) {
    allTimeSlots.push(`${i}:00`);
    allTimeSlots.push(`${i}:15`);
    allTimeSlots.push(`${i}:30`);
    allTimeSlots.push(`${i}:45`);
  }

  const now = new Date();
  const today = new Date(now.getTime() - now.getTimezoneOffset() * 60000).toISOString().split('T')[0];

  const isToday = selectedDate === today;

  const currentTotalMinutes = now.getHours() * 60 + now.getMinutes();

  const availableTimeSlots = isToday
    ? allTimeSlots.filter(time => {
      const [hours, minutes] = time.split(':').map(Number);
      const slotTotalMinutes = hours * 60 + minutes;
      return slotTotalMinutes > currentTotalMinutes;
    })
    : allTimeSlots;

  return (
    <div
      onClick={onToggle}
      className={`relative flex justify-between items-center rounded-[8px] hover:shadow-green-blur border bg-neutral-0 px-6 py-4 w-[189px] cursor-pointer ${isOpen ? 'z-30 border-green-200' : 'z-10 border-neutral-200'}`}
    >
      <div className='flex items-center gap-2 w-full'>
        <img src={timeIcon} alt="Time" />
        <span className='text-body-bold select-none truncate'>
          {value ? formatTimeDisplay(value) : 'Time'}
        </span>
      </div>

      <img src={openArrow} alt="Open dropdown" className={`${isOpen ? 'rotate-180' : ''}`} />

      {isOpen && (
        <div className='absolute top-full left-[-1px] mt-1 w-[calc(100%+2px)] max-h-[200px] overflow-y-auto bg-neutral-0 rounded-[8px] border border-neutral-200 flex flex-col shadow-lg z-50
          [&::-webkit-scrollbar]:w-1.5
          [&::-webkit-scrollbar-track]:bg-transparent
          [&::-webkit-scrollbar-thumb]:bg-neutral-200
          [&::-webkit-scrollbar-thumb]:rounded-full
          [scrollbar-width:thin]
          [scrollbar-color:theme(colors.neutral.200)_transparent]'>
          {availableTimeSlots.length > 0 ? (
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
              No available time for today
            </div>
          )}
        </div>
      )}
    </div>
  );
};

export default TimeSelectInput;
