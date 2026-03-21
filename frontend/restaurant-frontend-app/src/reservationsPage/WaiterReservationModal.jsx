import Modal from "../modal";
import close from '../bookTablePage/icons/close.svg';
import { useState } from "react";
import LocationSelect from "../bookTablePage/inputs/LocationSelect";
import CustomerCheckbox from "./CustomerCheckbox";
import GuestsInput from "../bookTablePage/inputs/GuestsInput";
import TimeSelectInput from "../bookTablePage/inputs/TimeSelectInput";

const WaiterReservationModal = ({isOpen, onClose}) => {
  const [isEditMode] = useState(false);
  const [isPending] = useState(false);
  const [capacity] = useState(5);
  const [guestsCount, setGuestsCount] = useState(1);

  return (
    <Modal isOpen={isOpen} onClose={onClose}>
      <div className='flex flex-col w-[496px] p-6 gap-[40px]'>
        <div className='flex items-center justify-between w-full'>
          <h2 className='text-h2'>{isEditMode ? 'Edit Reservation' : 'New Reservation'}</h2>
          <button onClick={onClose}>
            <img src={close} alt="Close Button"/>
          </button>
        </div>

        <div className='flex flex-col w-full gap-8'>
          <LocationSelect isForm={true} />

          <CustomerCheckbox />

          <GuestsInput
            value={guestsCount}
            onChange={(val) => setGuestsCount(val > capacity ? capacity : val)}
            isForm={true}
          />

          <div className='flex flex-col w-full gap-4'>
            <div className='flex flex-col w-full'>
              <h3 className='text-h3'>Time</h3>
              <span className='text-body'>Please choose your preferred time from the dropdowns below</span>
            </div>

            <div className='flex w-full gap-4'>
              <div className='flex flex-col w-full gap-1'>
                <span className='text-body-bold'>From</span>
                <TimeSelectInput
                  isForm={true}
                  isWorkable={true}
                />
              </div>

              <div className='flex flex-col w-full gap-1'>
                <span className='text-body-bold'>To</span>
                <TimeSelectInput
                  isOpen={false}
                  isForm={true}
                />
              </div>
            </div>
          </div>

          <LocationSelect isTableFilter={true} isForm={true} />
        </div>

        <button
          className={`w-full h-[56px] text-button text-neutral-0 py-2 px-4 rounded-[8px] ${isPending ? 'bg-neutral-400' : 'bg-green-200 hover:bg-green-300'}`}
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

export default WaiterReservationModal;
