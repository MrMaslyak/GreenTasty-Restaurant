import { useState } from "react";
import SortDropdown from "../locationPage/SortDropdown";

const FILTER_BUTTONS = [
  { id: 'APPETIZER', label: 'Appetizers' },
  { id: 'MAIN_COURSE', label: 'Main Courses' },
  { id: 'DESSERT', label: 'Desserts' },
];

const MenuFilters = ({ queryParams, updateParams }) => {
  const [activeFilter, setActiveFilter] = useState(FILTER_BUTTONS[0].id);

  const sortOptions = [
    { label: 'Dietary Preferences', value: 'calories' },
    { label: 'Highest Price', value: 'price,desc' },
    { label: 'Lowest Price', value: 'price,asc' },
    { label: 'Popularity Descending', value: 'popularity,desc' },
    { label: 'Popularity Ascending', value: 'popularity,asc' },
  ];

  return (
    <div className='w-full flex items-center justify-between'>
      <div className='flex items-center gap-4'>
        {FILTER_BUTTONS.map((button) => (
          <button
            key={button.label}
            onClick={() => {
              setActiveFilter(button.id);
              updateParams({ dishType: button.id || null });
            }}
            className={`w-[137px] text-button px-2 py-1 rounded-[8px]
              ${activeFilter === button.id ?
              'bg-green-200 text-neutral-0' :
              'bg-neutral-0 text-green-200 border border-green-200 hover:bg-green-100'}`}>
            {button.label}
          </button>
        ))}
      </div>

      <SortDropdown
        value={queryParams.sort}
        options={sortOptions}
        width='w-[212px]'
        onChange={(val) => updateParams({ sort: val || null })}
      />
    </div>
  );
};

export default MenuFilters;
