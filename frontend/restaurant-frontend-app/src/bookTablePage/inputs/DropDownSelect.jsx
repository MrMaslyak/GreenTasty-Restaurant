import locationIcon from '../icons/location.svg';
import greenLocationIcon from '../icons/greenLocation.svg';
import openArrow from '../icons/openArrow.svg';

const DropDownSelect = ({ value, onChange, options, isLoading, isError, isOpen, onToggle, notShowLocationIcon, isForm, isAdminPanelFilter, placeholder }) => {
  const selectedOption = options?.find(o => o.id === value);

  return (
    <div
      onClick={onToggle}
      className={`relative flex justify-between items-center rounded-[8px] hover:shadow-green-blur border bg-neutral-0 px-6 py-4 cursor-pointer ${isOpen ? 'z-30 border-green-200' : 'z-10 border-neutral-200'}
      ${notShowLocationIcon ? isForm ? 'w-full' : 'w-[200px]'
        : isForm ? 'w-full' : 'w-[360px]'}`}
    >
      <div className='flex items-center gap-2 w-full'>
        {!notShowLocationIcon && <img src={isForm ? greenLocationIcon : locationIcon} alt="Location" />}
        <span className={`text-body-bold truncate select-none ${isAdminPanelFilter && !selectedOption ? 'text-neutral-400' : ''}`}>
          {selectedOption ? (notShowLocationIcon ? (selectedOption.label || `Table ${selectedOption.tableNumber}`) : selectedOption.address)
          : (placeholder || (notShowLocationIcon ? 'Any table' : 'Location'))}
        </span>
      </div>

      <img src={openArrow} alt="Open dropdown" className={`${isOpen ? 'rotate-180' : ''}`} />

      {isOpen && !isLoading && !isError && (
        <div className='absolute top-full left-[-1px] mt-1 w-[calc(100%+2px)] max-h-[240px] overflow-y-auto bg-neutral-0 rounded-[8px] border border-neutral-200 flex flex-col shadow-lg z-50
          [&::-webkit-scrollbar]:w-1.5
          [&::-webkit-scrollbar-track]:bg-transparent
          [&::-webkit-scrollbar-thumb]:bg-neutral-200
          [&::-webkit-scrollbar-thumb]:rounded-full
          [scrollbar-width:thin]
          [scrollbar-color:theme(colors.neutral.200)_transparent]'>
          {options?.map((opt, index) => (
            <button
              type="button"
              key={opt.id}
              className={`w-full text-left py-1 px-2 hover:bg-green-100 ${index === 0 ? 'rounded-t-[8px]' : ''} ${index === options.length - 1 ? 'rounded-b-[8px]' : ''}`}
              onClick={(e) => {
                e.stopPropagation();
                onChange(opt.id);
                onToggle();
              }}
            >
              <span className='text-body-bold'>
                {notShowLocationIcon ? (opt.label || `Table ${opt.tableNumber}`) : opt.address}
              </span>
            </button>
          ))}
        </div>
      )}
    </div>
  );
};

export default DropDownSelect;
