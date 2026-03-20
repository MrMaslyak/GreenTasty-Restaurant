import { useState } from "react";
import InputTemplate from "../auth/input-template";

const CustomerCheckbox = () => {
  const [userType, setUserType] = useState('VISITOR');
  const [customerName, setCustomerName] = useState('');

  return (
    <div className='w-full flex flex-col gap-2'>
      <button
        onClick={() => setUserType('VISITOR')}
        className={`w-full flex items-center px-6 py-4 bg-neutral-0 border rounded-[8px] transition-all duration-300 hover:shadow-green-blur
        ${userType === 'VISITOR' ? 'border-green-200' : 'border-neutral-200'}`}>
        <div className='flex items-center gap-2'>
          <div className='w-6 h-6 border border-green-200 rounded-full flex items-center justify-center p-1'>
            <div className={`w-full h-full bg-green-200 rounded-full transition-transform duration-300 ${userType === 'VISITOR' ? 'scale-100' : 'scale-0'}`} />
          </div>
          <span className='text-body-bold'>Visitor</span>
        </div>
      </button>

      <div className='flex flex-col'>
        <button
          onClick={() => setUserType('CUSTOMER')}
          className={`w-full flex items-center px-6 py-4 bg-neutral-0 border rounded-[8px] transition-all duration-300 hover:shadow-green-blur
          ${userType === 'CUSTOMER' ? 'border-green-200' : 'border-neutral-200'}`}>
          <div className='flex items-center gap-2'>
            <div className='w-6 h-6 border border-green-200 rounded-full flex items-center justify-center p-1'>
              <div className={`w-full h-full bg-green-200 rounded-full transition-transform duration-300 ${userType === 'CUSTOMER' ? 'scale-100' : 'scale-0'}`} />
            </div>
            <span className='text-body-bold'>Existing Customer</span>
          </div>
        </button>

        <div
          className={`grid transition-[grid-template-rows,opacity] duration-300 ease-in-out ${
            userType === 'CUSTOMER' ? 'grid-rows-[1fr] opacity-100' : 'grid-rows-[0fr] opacity-0'
          }`}
        >
          <div className='overflow-hidden'>
            <div className='w-full flex p-6 bg-neutral-0 border border-green-200 rounded-[8px] mt-2'>
              <InputTemplate
                label="Customer's Name"
                type="text"
                placeholder="Enter Customer's Name"
                helperText="e.g. Jonson Doe"
                value={customerName}
                onChange={(e) => setCustomerName(e.target.value)}
                isWaiterForm={true}
              />
            </div>
          </div>
        </div>
      </div>
    </div>
  );
};

export default CustomerCheckbox;
