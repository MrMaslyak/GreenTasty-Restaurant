import { useState } from 'react';
import dropDownArrow from './dropDownArrow.svg';

const SortDropdown = () => {
  const [isOpen, setIsOpen] = useState(false);
  const [selected, setSelected] = useState('Top rated first');

  const options = ['Top rated first', 'Low rated first', 'Newest first', 'Oldest first'];

  return (
    <div className="relative w-[147px] text-nowrap">
      <button
        onClick={() => setIsOpen(!isOpen)}
        className='bg-neutral-0 border border-green-200 py-1 px-2 flex gap-2 rounded-[8px] items-center'
      >
        <span className='text-green-200 text-button'>{selected}</span>
        <img src={dropDownArrow} alt="Arrow" className={`${!isOpen ? 'rotate-180' : ''}`}/>
      </button>

      {isOpen && (
        <div className='absolute top-full mt-1 flex flex-col border border-neutral-200 bg-neutral-0 rounded-[8px] w-[147px] z-10'>
          {options.map((option) => (
            <button
              key={option}
              onClick={() => { setSelected(option); setIsOpen(false); }}
              className='h-8 w-full text-button-light py-1 px-2 flex gap-3 hover:bg-neutral-200'
            >
              {option}
            </button>
          ))}
        </div>
      )}
    </div>
  );
};

export default SortDropdown;
