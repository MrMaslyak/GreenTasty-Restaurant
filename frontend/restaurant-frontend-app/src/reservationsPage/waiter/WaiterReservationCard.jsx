import locationIcon from "../icons/location.svg";
import date from "../icons/date.svg";
import time from "../icons/time.svg";
import guests from "../icons/guests.svg";
import person from "../icons/person.svg";
import { formatDateDisplay, formatTimeSlot } from "../../bookTablePage/formatTimeSlot";
import useReservationActions from "../useReservationActions";

const WaiterReservationCard = ({ item, onEdit }) => {
  const { formatUserType, handleCancel } = useReservationActions();

  return (
    <div className='flex flex-col w-[432px] h-[304px] rounded-[24px] p-6 gap-4 bg-neutral-0 shadow-neutral-card'>
      <div className='flex items-center w-full justify-between'>
        <div className='flex items-center gap-2'>
          <img src={locationIcon} alt=""/>
          <span className='text-body-bold'>{item.locationAddress}</span>
        </div>
        <span className='text-button-light'>Table {parseInt(item.tableNumber)}</span>
      </div>

      <div className='flex flex-col w-[386px] h-full justify-between'>
        <div className='flex flex-col gap-2'>
          <div className='flex items-center w-full gap-2'>
            <img src={date} alt="Date"/>
            <span className='text-body-bold'>{formatDateDisplay(item.date)}</span>
          </div>
          <div className='flex items-center w-full gap-2'>
            <img src={time} alt="Time"/>
            <span className='text-body-bold'>{formatTimeSlot(item.timeSlot)}</span>
          </div>
          <div className='flex items-center w-full gap-2'>
            <img src={person} alt="Person"/>
            <span className='text-body-bold'>{formatUserType(item.clientType)} {item.clientName}</span>
          </div>
          <div className='flex items-center w-full gap-2'>
            <img src={guests} alt="Guests"/>
            <span className='text-body-bold'>{parseInt(item.guestsNumber)} Guest{parseInt(item.guestsNumber) === 1 ? '' : 's'}</span>
          </div>
        </div>

        <div className='w-full flex gap-4 justify-end items-center'>
          <button
            onClick={() => handleCancel(item.reservationId)}
            className='h-8 border-b border-neutral-900 py-1 text-neutral-900 text-button-light hover:text-green-200 hover:border-green-200'>
            Cancel
          </button>
          <button
            onClick={onEdit}
            className='w-[120px] text-button text-green-200 px-3 py-2 border border-green-200 bg-neutral-0 rounded-[8px] hover:bg-green-100'>
            Edit
          </button>
        </div>
      </div>
    </div>
  );
};

export default WaiterReservationCard;
