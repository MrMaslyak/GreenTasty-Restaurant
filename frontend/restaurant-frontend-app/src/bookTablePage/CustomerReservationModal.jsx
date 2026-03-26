import {useState, useEffect} from "react";
import Modal from "../modal";
import close from "./icons/close.svg";
import GuestsInput from "./inputs/GuestsInput";
import TimeSelectInput from "./inputs/TimeSelectInput";
import {formatDateDisplay} from "./formatTimeSlot";
import useReservationSubmit from "./useReservationSubmit";

const CustomerReservationModal = ({isOpen, onClose, onSuccessCallback, data}) => {
  const [guestsCount, setGuestsCount] = useState(1);
  const [selectedSlot, setSelectedSlot] = useState("");
  const [isTimeFromOpen, setIsTimeFromOpen] = useState(false);

  const {handleSubmit, isPending, isEditMode, timeFrom, timeTo} = useReservationSubmit({
    data, guestsCount, selectedSlot, onClose, onSuccessCallback,
  });

  useEffect(() => {
    if (data) {
      setGuestsCount(data.guests);

      if (data.timeFrom && data.timeTo) {
        setSelectedSlot(`${data.timeFrom}-${data.timeTo}`);
      } else if (data.timeSlot) {
        setSelectedSlot(data.timeSlot);
      }
    }
  }, [data]);

  if (!data) return null;

  const {locationAddress, tableNumber, capacity, date, availableSlots = []} = data;
  const displayDate = formatDateDisplay(date);

  const availableFromTimes = availableSlots.map(slot => slot.split('-')[0]);

  const handleTimeChange = (newTimeFrom) => {
    const fullSlot = availableSlots.find(slot => slot.startsWith(newTimeFrom));
    if (fullSlot) {
      setSelectedSlot(fullSlot);
    }
  };

  return (
    <Modal isOpen={isOpen} onClose={onClose}>
      <div className='flex flex-col w-[496px] p-6 gap-[40px]'>
        <div className='flex flex-col w-full'>
          <div className='flex items-center justify-between w-full'>
            <h2 className='text-h2'>{isEditMode ? 'Edit Reservation' : 'Make a Reservation'}</h2>
            <button onClick={onClose}>
              <img src={close} alt="Close Button"/>
            </button>
          </div>

          <span className='text-body'>
            <span>You are {isEditMode ? 'editing your reservation' : 'making a reservation'} at </span>
            <span className='text-body-bold'>{locationAddress}, Table {tableNumber},</span><br/>
            <span>for </span>
            <span className='text-body-bold'>{displayDate}</span>
          </span>
        </div>

        <div className='flex flex-col w-full gap-8'>
          <div className='flex flex-col w-full gap-6'>
            <div className='flex flex-col w-full text-body'>
              <h3 className='text-h3'>Guests</h3>
              <span>Please specify the number of guests.<br/></span>
              <span>Table seating capacity: {capacity} people</span>
            </div>

            <GuestsInput
              value={guestsCount}
              onChange={(val) => setGuestsCount(val > capacity ? capacity : val)}
              isForm={true}
            />
          </div>

          <div className='flex flex-col w-full gap-4'>
            <div className='flex flex-col w-full'>
              <h3 className='text-h3'>Time</h3>
              <span className='text-body'>Please choose your preferred time from the dropdowns below</span>
            </div>

            <div className='flex w-full gap-4'>
              <div className='flex flex-col w-full gap-1'>
                <span className='text-body-bold'>From</span>
                <TimeSelectInput
                  value={timeFrom}
                  onChange={handleTimeChange}
                  isOpen={isTimeFromOpen}
                  onToggle={() => setIsTimeFromOpen(!isTimeFromOpen)}
                  availableTimeSlots={availableFromTimes}
                  isForm={true}
                  isWorkable={true}
                />
              </div>

              <div className='flex flex-col w-full gap-1'>
                <span className='text-body-bold'>To</span>
                <TimeSelectInput
                  value={timeTo}
                  isOpen={false}
                  isForm={true}
                />
              </div>
            </div>
          </div>
        </div>

        <button
          onClick={handleSubmit}
          className={`w-full h-[56px] text-button text-neutral-0 py-2 px-4 rounded-[8px] ${isPending ? 'bg-neutral-400' : 'bg-green-200'}`}
          disabled={isPending}
        >
          {isPending
            ? (isEditMode ? 'Saving...' : 'Making Reservation...')
            : (isEditMode ? 'Save Changes' : 'Make a Reservation')
          }
        </button>
      </div>
    </Modal>
  );
};

export default CustomerReservationModal;
