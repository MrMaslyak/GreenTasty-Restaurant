import locIcon from '../homepage/location.svg';
import greenTime from './icons/greenTime.svg';
import greenPlus from './icons/greenPlus.svg';
import { formatTimeSlot } from "./formatTimeSlot";

const TableCard = ({ table, index, displayDate, onSlotClick, onShowAll }) => {
  return (
    <div
      className='flex items-center w-[664px] opacity-0 animate-fade-in-up'
      style={{ animationDelay: `${index * 150}ms` }}
    >
      <img
        src={table.locationImgUrl}
        alt="Location"
        className='object-cover w-[200px] h-[300px] rounded-l-[24px] shadow-neutral-card'
      />

      <div className='w-full h-[300px] bg-neutral-0 flex flex-col p-6 gap-4 rounded-r-[24px] shadow-neutral-card'>
        <div className='flex items-center w-full justify-between'>
          <div className='flex items-center gap-2 w-full'>
            <img src={locIcon} alt="Location Icon" />
            <span className='text-body-bold'>{table.locationAddress}</span>
          </div>
          <span className='text-body-bold text-nowrap'>Table {table.tableNumber}</span>
        </div>

        <div className='w-[326px]'>
          <span className='text-body-bold'>Table seating capacity: {table.capacity} people</span>
        </div>

        <div className='w-[416px] flex flex-col gap-3'>
          <span className='text-body-bold text-nowrap'>
            {table.availableSlots.length} slots available for {displayDate}:
          </span>

          <div className='w-full grid grid-cols-1 md:grid-cols-2 gap-2'>
            {table.availableSlots.slice(0, 5).map((slot) => (
              <button
                key={slot}
                onClick={() => onSlotClick(table, slot)}
                className='w-[208px] flex items-center gap-2 p-2 border border-green-200 rounded-[8px] hover:bg-green-100'
              >
                <div className='flex items-center gap-2'>
                  <img src={greenTime} alt="Time Icon" />
                  <span className='text-body-bold'>{formatTimeSlot(slot)}</span>
                </div>
              </button>
            ))}

            {table.availableSlots.length > 5 && (
              <button
                onClick={() => onShowAll(table)}
                className='flex items-center'
              >
                <div className='flex items-center gap-2 p-2 border border-green-200 rounded-[8px] hover:bg-green-100'>
                  <img src={greenPlus} alt="Plus Icon" />
                  <span className='text-body-bold text-nowrap'>Show all</span>
                </div>
              </button>
            )}
          </div>
        </div>
      </div>
    </div>
  );
};

export default TableCard;
