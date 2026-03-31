import { useState, useEffect, useRef } from "react";
import InputTemplate from "../../auth/input-template";
import { useCustomerSearch } from "../api";
import SmallLoader from "../SmallLoader";

const useDebounce = (value, delay) => {
  const [debouncedValue, setDebouncedValue] = useState(value);
  useEffect(() => {
    const handler = setTimeout(() => {
      setDebouncedValue(value);
    }, delay);
    return () => clearTimeout(handler);
  }, [value, delay]);
  return debouncedValue;
};

const CustomerCheckbox = ({ clientType, onClientTypeChange, customerId, onCustomerSelect }) => {
  const [inputValue, setInputValue] = useState('');
  const [isDropdownOpen, setIsDropdownOpen] = useState(false);
  const dropdownRef = useRef(null);

  const debouncedSearch = useDebounce(inputValue, 500);

  const { data: searchResults, isFetching } = useCustomerSearch(debouncedSearch);

  const isSearching = (inputValue !== debouncedSearch) || isFetching;

  useEffect(() => {
    const handleClickOutside = (event) => {
      if (dropdownRef.current && !dropdownRef.current.contains(event.target)) {
        setIsDropdownOpen(false);
      }
    };
    document.addEventListener("mousedown", handleClickOutside);
    return () => document.removeEventListener("mousedown", handleClickOutside);
  }, []);

  const handleTypeChange = (type) => {
    onClientTypeChange(type);
    if (type === 'WAITER') {
      setInputValue('');
      onCustomerSelect(null);
    }
  };

  const handleInputChange = (e) => {
    setInputValue(e.target.value);
    setIsDropdownOpen(true);
    if (customerId) onCustomerSelect(null);
  };

  const handleSelectCustomer = (customer) => {
    setInputValue(`${customer.firstName} ${customer.lastName}`);
    onCustomerSelect(customer.email);
    setIsDropdownOpen(false);
  };

  return (
    <div className='w-full flex flex-col gap-2'>
      <button
        onClick={() => handleTypeChange('WAITER')}
        className={`w-full flex items-center px-6 py-4 bg-neutral-0 border rounded-[8px] transition-all duration-300 hover:shadow-green-blur
        ${clientType === 'WAITER' ? 'border-green-200' : 'border-neutral-200'}`}>
        <div className='flex items-center gap-2'>
          <div className='w-6 h-6 border border-green-200 rounded-full flex items-center justify-center p-1'>
            <div
              className={`w-full h-full bg-green-200 rounded-full transition-transform duration-300 ${clientType === 'WAITER' ? 'scale-100' : 'scale-0'}`}/>
          </div>
          <span className='text-body-bold'>Visitor</span>
        </div>
      </button>

      <div className='flex flex-col'>
        <button
          onClick={() => handleTypeChange('CUSTOMER')}
          className={`w-full flex items-center px-6 py-4 bg-neutral-0 border rounded-[8px] transition-all duration-300 hover:shadow-green-blur
          ${clientType === 'CUSTOMER' ? 'border-green-200' : 'border-neutral-200'}`}>
          <div className='flex items-center gap-2'>
            <div className='w-6 h-6 border border-green-200 rounded-full flex items-center justify-center p-1'>
              <div
                className={`w-full h-full bg-green-200 rounded-full transition-transform duration-300 ${clientType === 'CUSTOMER' ? 'scale-100' : 'scale-0'}`}/>
            </div>
            <span className='text-body-bold'>Existing Customer</span>
          </div>
        </button>

        <div
          className={`grid transition-[grid-template-rows,opacity] duration-300 ease-in-out ${
            clientType === 'CUSTOMER' ? 'grid-rows-[1fr] opacity-100' : 'grid-rows-[0fr] opacity-0'
          }`}
        >
          <div className={isDropdownOpen ? 'overflow-visible' : 'overflow-hidden'}>
            <div className='relative w-full flex p-6 bg-neutral-0 border border-green-200 rounded-[8px] mt-2'
                 ref={dropdownRef}>
              <InputTemplate
                label="Customer's Name"
                type="text"
                placeholder="Enter Customer's Name "
                helperText={customerId ? "Customer selected" : "e.g. Jonson Doe"}
                isValid={!!customerId}
                value={inputValue}
                onChange={handleInputChange}
                onFocus={() => {
                  if (inputValue.length >= 3) setIsDropdownOpen(true);
                }}
                isWaiterForm={true}

                dropdownContent={
                  isDropdownOpen && inputValue.length >= 3 ? (
                    <div className='max-h-[200px] overflow-y-auto bg-neutral-0 rounded-[8px] border border-neutral-200 flex flex-col'>
                      {isSearching ? (
                        <div className="py-3 px-4 text-center text-neutral-400 text-body">
                          <SmallLoader />
                        </div>
                      ) : searchResults && searchResults.length > 0 ? (
                        searchResults.map((customer) => (
                          <button
                            key={customer.email}
                            type="button"
                            className="w-full text-left py-1 px-2 hover:bg-green-100 border-b border-neutral-100 last:border-0"
                            onClick={() => handleSelectCustomer(customer)}
                          >
                            <span className='text-body-bold flex items-center justify-between'>
                              <span>{customer.firstName} {customer.lastName}</span>
                              <span className='text-caption text-neutral-400'>{customer.email}</span>
                            </span>
                          </button>
                        ))
                      ) : (
                        <div className="py-3 px-4 text-center text-neutral-400 text-body">No customers found</div>
                      )}
                    </div>
                  ) : null
                }
              />
            </div>
          </div>
        </div>
      </div>
    </div>
  );
};

export default CustomerCheckbox;
