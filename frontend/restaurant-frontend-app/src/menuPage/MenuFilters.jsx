import { useState } from "react";
import SortDropdown from "../locationPage/SortDropdown";

const FILTER_BUTTONS = [
  {id: 'appetizers', label: 'Appetizers'},
  {id: 'courses', label: 'Main Courses'},
  {id: 'desserts', label: 'Desserts'},
];

const MenuFilters = () => {
  const [activeFilter, setActiveFilter] = useState(FILTER_BUTTONS[0].id);

  const sortOptions = [
    { label: 'Dietary Preferences', value: '' },
    { label: 'Highest Price', value: '' },
    { label: 'Lowest Price', value: '' },
    { label: 'Popularity Descending', value: '' },
    { label: 'Popularity Ascending', value: '' }
  ];

  return (
    <div className='w-full flex items-center justify-between'>
      <div className='flex items-center gap-4'>
        {FILTER_BUTTONS.map((button) => (
          <button
            key={button.label}
            onClick={() => {setActiveFilter(button.id)}}
            className={`w-[137px] text-button px-2 py-1 rounded-[8px]
          ${activeFilter === button.id ?
              'bg-green-200 text-neutral-0' :
              'bg-neutral-0 text-green-200 border border-green-200 hover:bg-green-100'}`}>
            {button.label}
          </button>
        ))}
      </div>

      <SortDropdown options={sortOptions} width='w-[212px]'/>
    </div>
  );
};

export default MenuFilters;
