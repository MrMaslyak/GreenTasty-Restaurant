import check from './check.svg';
import cross from './cross.svg';
import { useAlert } from '../alertContext';

const Alert = () => {
  const { alert, closeAlert } = useAlert();

  if (!alert.isOpen) return null;

  return (
    <div className='absolute top-[13%] right-[5%] w-[416px] border border-green-200 bg-green-100 flex py-3 px-4 rounded-lg z-50'>
      <div className='w-6 h-6 flex justify-center items-center mr-4 shrink-0'>
        <img src={check} alt='Success mark' />
      </div>
      <div className='w-full flex flex-col gap-1 relative pr-6'>
        <p className='text-body-bold text-neutral-900'>Success</p>
        <p className='text-body text-neutral-900'>{alert.message}</p>
        <button
          onClick={closeAlert}
          className='flex items-center justify-center w-5 h-5 absolute right-0 top-0 cursor-pointer'
        >
          <img src={cross} alt='Close notification' />
        </button>
      </div>
    </div>
  );
};

export default Alert;
