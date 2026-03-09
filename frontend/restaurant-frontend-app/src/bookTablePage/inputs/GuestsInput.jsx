import guestsIcon from '../icons/guests.svg';
import plus from '../icons/plus.svg';
import minus from '../icons/minus.svg';

const GuestsInput = ({ value, onChange }) => {
  return (
    <div className="relative flex justify-between items-center rounded-[8px] hover:shadow-green-blur border bg-neutral-0 px-6 py-4 w-[255px] z-10 border-neutral-200">
      <div className='flex items-center gap-2 w-full'>
        <img src={guestsIcon} alt="Guests" />
        <span className='text-body-bold select-none'>Guests</span>
      </div>

      <div className='w-[104px] shrink-0 flex items-center justify-between'>
        <button
          type="button"
          onClick={() => onChange(Math.max(1, value - 1))}
          className='rounded-[8px] py-1 px-2 flex items-center justify-center border border-green-200 hover:bg-green-50 transition-colors'
        >
          <img src={minus} alt="Minus" />
        </button>

        <span className='text-body-bold w-4 flex justify-center items-center'>{value}</span>

        <button
          type="button"
          onClick={() => onChange(Math.max(1, value + 1))}
          className='rounded-[8px] py-1 px-2 flex items-center justify-center border border-green-200 hover:bg-green-50 transition-colors'
        >
          <img src={plus} alt="Plus" />
        </button>
      </div>
    </div>
  );
};

export default GuestsInput;
