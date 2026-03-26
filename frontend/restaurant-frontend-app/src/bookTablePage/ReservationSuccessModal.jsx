import Modal from "../modal";
import close from "./icons/close.svg";
import {formatDateDisplay, formatTimeDisplay} from "./formatTimeSlot";
import {useDeleteBooking} from "./api";

const ReservationSuccessModal = ({isOpen, onClose, onEdit, data}) => {
  const {mutate: deleteBooking, isPending} = useDeleteBooking();

  if (!data) return null;

  const displayDate = formatDateDisplay(data.date);
  const [timeFrom, timeTo] = data.time ? data.time.split('-') : ["", ""];

  const handleCancelReservation = () => {
    deleteBooking(data.reservationId, {
      onSuccess: () => {
        onClose();
      }
    });
  };

  return (
    <Modal isOpen={isOpen} onClose={onClose}>
      <div className='w-[496px] p-6 flex flex-col gap-[40px]'>
        <div className='flex items-center justify-between w-full'>
          <h2 className='text-h2'>Reservation Confirmed!</h2>

          <button onClick={onClose}>
            <img src={close} alt="Close Button"/>
          </button>
        </div>

        <div className='flex flex-col w-full gap-3 text-body'>
          <span>
            <span>Your table reservation at </span>
            <span className='text-body-bold'>Green & Tasty</span>
            <span> for </span>
            <span className='text-body-bold'>{data.guests} people</span>
            <span> on </span>
            <span className='text-body-bold'>{displayDate},</span>
            <span> from </span>
            <span className='text-body-bold'>{formatTimeDisplay(timeFrom)}</span>
            <span> to </span>
            <span className='text-body-bold'>{formatTimeDisplay(timeTo)}</span>
            <span> at </span>
            <span className='text-body-bold'>Table {data.tableNumber}</span>
            <span> has been successfully made.</span>
          </span>

          <span>
            <span>We look forward to welcoming you at </span>
              <span className='text-body-bold'>{data.locationAddress}.</span>
          </span>
          <span>If you need to modify or cancel your reservation, you can do so up to 30 min. before the reservation time.</span>
        </div>

        <div className='w-full flex gap-4'>
          <button
            onClick={handleCancelReservation}
            disabled={isPending}
            className={`w-full bg-neutral-0 rounded-[8px] border text-button py-2 px-3 
            ${isPending ? 'text-neutral-400 border-neutral-200' : 'border-green-200 text-green-200 hover:bg-green-100 '}`}
          >
            {isPending ? 'Canceling...' : 'Cancel Reservation'}
          </button>
          <button
            onClick={onEdit}
            className='w-full bg-green-200 rounded-[8px] text-button text-neutral-0 py-2 px-3 hover:bg-green-300'
          >
            Edit Reservation
          </button>
        </div>
      </div>
    </Modal>
  );
};

export default ReservationSuccessModal;
