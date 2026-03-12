import guestsIcon from '../icons/guests.svg';
import plus from '../icons/plus.svg';
import minus from '../icons/minus.svg';
import greenGuests from "../icons/greenGuests.svg";

const GuestsInput = ({value, onChange, isForm}) => {
  return (
    <div className={`relative flex justify-between items-center rounded-[8px] hover:shadow-green-blur border bg-neutral-0 px-6 py-4 z-10 border-neutral-200 
    ${isForm ? 'w-full' : 'w-[255px]'}`}>
      <div className='flex items-center gap-2 w-full'>
        <img src={isForm ? greenGuests : guestsIcon} alt="Guests"/>
        <span className='text-body-bold select-none'>Guests</span>
      </div>

      <div className={`shrink-0 flex items-center justify-between w-[104px]`}>
        <button
          type="button"
          onClick={() => onChange(Math.max(1, value - 1))}
          className='rounded-[8px] py-1 px-2 flex items-center justify-center border border-green-200 hover:bg-green-50 transition-colors'
        >
          <img src={minus} alt="Minus"/>
        </button>

        <span className='text-body-bold w-4 flex justify-center items-center'>{value}</span>

        <button
          type="button"
          onClick={() => onChange(Math.max(1, value + 1))}
          className='rounded-[8px] py-1 px-2 flex items-center justify-center border border-green-200 hover:bg-green-50 transition-colors'
        >
          <img src={plus} alt="Plus"/>
        </button>
      </div>
    </div>
  );
};

export default GuestsInput;
