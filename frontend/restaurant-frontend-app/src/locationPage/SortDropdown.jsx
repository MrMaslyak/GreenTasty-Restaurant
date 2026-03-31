import { useState } from 'react';
import dropDownArrow from './dropDownArrow.svg';

const SortDropdown = ({ value, onChange, options, width, forAdmin }) => {
  const [isOpen, setIsOpen] = useState(false);

  const selectedLabel = options.find(opt => opt.value === value)?.label || forAdmin ? 'Download' : '';

  return (
    <div className="relative text-nowrap">
      <button
        onClick={() => setIsOpen(!isOpen)}
        className={`bg-neutral-0 border border-green-200 py-1 px-2 flex gap-2 rounded-[8px] items-center justify-between
        ${width} ${!isOpen ? 'hover:bg-green-100' : ''}`}
      >
        <span className='text-green-200 text-button'>{selectedLabel}</span>
        <img src={dropDownArrow} alt="Arrow" className={`${!isOpen ? 'rotate-180' : ''}`}/>
      </button>

      {isOpen && (
        <div className='absolute top-full mt-1 flex flex-col border border-neutral-200 bg-neutral-0 rounded-[8px] w-full z-10'>
          {options.map((option) => (
            <button
              key={option.value}
              onClick={() => {
                onChange(option.value);
                setIsOpen(false);
              }}
              className='h-8 w-full text-button-light py-1 px-2 flex gap-3 hover:bg-green-100'
            >
              {option.label}
            </button>
          ))}
        </div>
      )}
    </div>
  );
};

export default SortDropdown;
