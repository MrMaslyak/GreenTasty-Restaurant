import location from "./icons/location.svg";
import date from "./icons/date.svg";
import time from "./icons/time.svg";
import guests from "./icons/guests.svg";
import person from "./icons/person.svg";

const WaiterReservationCard = ({ reservation }) => {
  return (
    <div className='flex flex-col w-[432px] h-[304px] rounded-[24px] p-6 gap-4 bg-neutral-0 shadow-neutral-card'>
      <div className='flex items-center w-full justify-between'>
        <div className='flex items-center gap-2'>
          <img src={location} alt=""/>
          <span className='text-body-bold'>Location</span>
        </div>
        <span className='text-button-light'>Table 1</span>
      </div>

      <div className='flex flex-col w-[386px] h-full justify-between'>
        <div className='flex flex-col gap-2'>
          <div className='flex items-center w-full gap-2'>
            <img src={date} alt="Date"/>
            <span className='text-body-bold'>Oct 14, 2024</span>
          </div>
          <div className='flex items-center w-full gap-2'>
            <img src={time} alt="Time"/>
            <span className='text-body-bold'>10:30 a.m. - 11:30 a.m.</span>
          </div>
          <div className='flex items-center w-full gap-2'>
            <img src={person} alt="Person"/>
            <span className='text-body-bold'>Customer Jasmine Smith</span>
          </div>
          <div className='flex items-center w-full gap-2'>
            <img src={guests} alt="Guests"/>
            <span className='text-body-bold'>2 Guests</span>
          </div>
        </div>

        <div className='w-full flex gap-4 justify-end items-center'>
          <button className='h-8 border-b border-neutral-900 py-1 text-neutral-900 text-button-light hover:text-green-200 hover:border-green-200'>
            Cancel
          </button>
          <button className='w-[120px] text-button text-green-200 px-3 py-2 border border-green-200 bg-neutral-0 rounded-[8px] hover:bg-green-100'>
            Edit
          </button>
        </div>
      </div>
    </div>
  );
};

export default WaiterReservationCard;
