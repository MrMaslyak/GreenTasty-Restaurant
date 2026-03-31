import { useState } from 'react';
import openArrow from '../../bookTablePage/icons/openArrow.svg';
import rightArrow from './assets/rightArrow.svg';
import leftArrow from './assets/leftArrow.svg';

const MONTH_NAMES = [
  "January", "February", "March", "April", "May", "June",
  "July", "August", "September", "October", "November", "December"
];
const WEEKDAYS = ['M', 'T', 'W', 'T', 'F', 'S', 'S'];

const formatDate = (date) => {
  if (!date) return null;
  const year = date.getFullYear();
  const month = String(date.getMonth() + 1).padStart(2, '0');
  const day = String(date.getDate()).padStart(2, '0');
  return `${year}-${month}-${day}`;
};

const parseDate = (dateString) => {
  if (!dateString) return null;
  const dateOnly = dateString.slice(0, 10);
  const [year, month, day] = dateOnly.split('-');
  return new Date(year, month - 1, day);
};

const DateRangeSelect = ({ value, onChange, isOpen, onToggle, placeholder }) => {
  const startDate = parseDate(value?.start);
  const endDate = parseDate(value?.end);

  const [viewDate, setViewDate] = useState(startDate || new Date());
  const [hoverDate, setHoverDate] = useState(null);

  const year = viewDate.getFullYear();
  const month = viewDate.getMonth();

  const daysInMonth = new Date(year, month + 1, 0).getDate();

  let firstDayOfMonth = new Date(year, month, 1).getDay();
  firstDayOfMonth = firstDayOfMonth === 0 ? 7 : firstDayOfMonth;

  const handlePrevMonth = (e) => {
    e.stopPropagation();
    setViewDate(new Date(year, month - 1, 1));
  };

  const handleNextMonth = (e) => {
    e.stopPropagation();
    setViewDate(new Date(year, month + 1, 1));
  };

  const handleDayClick = (day, e) => {
    e.stopPropagation();
    const clickedDate = new Date(year, month, day);

    if (!startDate || (startDate && endDate)) {
      onChange({ start: formatDate(clickedDate), end: null });
    } else {
      if (clickedDate < startDate) {
        onChange({ start: formatDate(clickedDate), end: formatDate(startDate) });
      } else {
        onChange({ start: formatDate(startDate), end: formatDate(clickedDate) });
      }

      setTimeout(() => {
        setHoverDate(null);
        onToggle();
      }, 500);
    }
  };

  const formatDisplayDate = () => {
    if (!startDate) return placeholder;
    const format = (d) => `${MONTH_NAMES[d.getMonth()].slice(0, 3)} ${d.getDate()}, ${d.getFullYear()}`;
    if (startDate && !endDate) return `${format(startDate)} - ...`;
    return `${format(startDate)} - ${format(endDate)}`;
  };

  return (
    <div
      onClick={onToggle}
      className={`relative flex justify-between items-center rounded-[8px] hover:shadow-green-blur border bg-neutral-0 px-6 py-4 cursor-pointer 
      ${isOpen ? 'z-30 border-green-200' : 'z-10 border-neutral-200'} w-full`}
    >
      <div className='flex items-center gap-2 w-full'>
        <span className={`text-body-bold truncate select-none ${!startDate ? 'text-neutral-400' : 'text-neutral-900'}`}>
          {formatDisplayDate()}
        </span>
      </div>

      <img src={openArrow} alt="Open dropdown" className={`${isOpen ? 'rotate-180' : ''}`}/>

      {isOpen && (
        <div
          className='absolute top-full left-[-1px] mt-1 p-4 w-[calc(100%+2px)] bg-neutral-0 rounded-[6px] border border-neutral-200 z-50 cursor-default shadow-green-blur'
          onClick={(e) => e.stopPropagation()}
        >
          <div className='flex flex-col gap-4'>
            <div className='w-full flex items-center justify-between px-2'>
              <button
                onClick={handlePrevMonth}
                className='rounded-full transition-colors hover:bg-neutral-100'
              >
                <img src={leftArrow} alt="Previous Month"/>
              </button>
              <h3 className='text-h3'>
                {MONTH_NAMES[month]} {year}
              </h3>
              <button onClick={handleNextMonth} className='hover:bg-neutral-100 rounded-full transition-colors'>
                <img src={rightArrow} alt="Next Month"/>
              </button>
            </div>

            <div className='w-full'>
              <div className='grid grid-cols-7'>
                {WEEKDAYS.map((day, i) => (
                  <div key={i} className='text-body text-center py-1 border-b border-neutral-200'>
                    {day}
                  </div>
                ))}
              </div>

              <div
                className='grid grid-cols-7'
                onMouseLeave={() => { if (startDate && !endDate) setHoverDate(null); }}
              >
                {Array.from({ length: daysInMonth }, (_, i) => i + 1).map((day) => {
                  const currentDate = new Date(year, month, day);
                  const currentTs = currentDate.getTime();

                  const startTs = startDate?.getTime();
                  const endTs = endDate?.getTime() || hoverDate?.getTime();

                  const isStart = startTs === currentTs;
                  const isEnd = endDate?.getTime() === currentTs;
                  const isHoveredDay = hoverDate?.getTime() === currentTs && !endDate;

                  let isBetween = false;
                  let isMin = false;
                  let isMax = false;

                  if (startTs && endTs) {
                    const minTs = Math.min(startTs, endTs);
                    const maxTs = Math.max(startTs, endTs);
                    isMin = currentTs === minTs;
                    isMax = currentTs === maxTs;
                    isBetween = currentTs > minTs && currentTs < maxTs;
                  }

                  let bgClass = "bg-transparent";

                  if (startTs && endTs && startTs !== endTs) {
                    if (isBetween) bgClass = "bg-green-100";
                    else if (isMin) bgClass = "bg-green-100 rounded-l-full";
                    else if (isMax) bgClass = "bg-green-100 rounded-r-full";
                  }

                  return (
                    <div
                      key={day}
                      className={`relative flex items-center justify-center h-10 w-full ${bgClass}`}
                      style={day === 1 ? { gridColumnStart: firstDayOfMonth } : {}}
                      onMouseEnter={() => {
                        if (startDate && !endDate) {
                          setHoverDate(currentDate);
                        }
                      }}
                    >
                      <button
                        onClick={(e) => handleDayClick(day, e)}
                        className={`w-10 h-10 rounded-full flex items-center justify-center z-10 transition-colors text-body-bold
                          ${(isStart || isEnd) ? 'bg-green-200 text-neutral-0' : ''}
                          ${(!isStart && !isEnd && !isBetween && !isHoveredDay) ? 'hover:bg-neutral-100' : ''}
                        `}
                      >
                        {day}
                      </button>
                    </div>
                  );
                })}
              </div>
            </div>
          </div>
        </div>
      )}
    </div>
  );
};

export default DateRangeSelect;
