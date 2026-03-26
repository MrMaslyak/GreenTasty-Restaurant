import Modal from "../modal";
import close from "./icons/close.svg";
import greenTime from "./icons/greenTime.svg";
import { formatTimeSlot } from "./formatTimeSlot";

const AllSlotsModal = ({ table, displayDate, onClose, onSlotClick }) => {
  return (
    <Modal isOpen={!!table} onClose={onClose}>
      {table && (
        <div className='flex flex-col p-6 gap-[40px]'>
          <div className='w-full flex flex-col gap-4'>
            <div className='flex items-center justify-between w-full'>
              <h2 className='text-h2'>Available slots</h2>
              <button onClick={onClose}>
                <img src={close} alt="Close Button" />
              </button>
            </div>

            <div className='text-body'>
              <span>There are </span>
              <span className='text-body-bold'>{table.availableSlots.length} slots</span>
              <span> available at </span>
              <span className='text-body-bold'>
                {table.locationAddress}, Table {table.tableNumber},
              </span><br />
              <span>for </span>
              <span className='text-body-bold'>{displayDate}</span>
            </div>
          </div>

          <div className='grid grid-cols-2 gap-2 max-h-[400px] overflow-y-auto custom-scrollbar pr-2'>
            {table.availableSlots.map((slot) => (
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
          </div>
        </div>
      )}
    </Modal>
  );
};

export default AllSlotsModal;
