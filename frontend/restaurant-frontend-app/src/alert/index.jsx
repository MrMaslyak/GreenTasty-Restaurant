import { motion, AnimatePresence } from 'framer-motion';
import check from './check.svg';
import cross from './cross.svg';
import { useAlert } from './AlertContext';

const Alert = () => {
  const { alert, closeAlert } = useAlert();

  return (
    <AnimatePresence>
      {alert.isOpen && (
        <motion.div
          initial={{ opacity: 0, x: 100, scale: 0.9 }}
          animate={{ opacity: 1, x: 0, scale: 1 }}
          exit={{ opacity: 0, x: 50, scale: 0.95, transition: { duration: 0.2 } }}
          transition={{ type: 'spring', stiffness: 300, damping: 25 }}

          className='fixed top-[88px] right-[40px] border border-green-200 bg-green-100 flex py-3 px-4 rounded-lg z-50 shadow-lg'
        >
          <div className='w-6 h-6 flex justify-center items-center mr-4 shrink-0'>
            <img src={check} alt='Success mark'/>
          </div>

          <div className='w-full flex flex-col gap-1 relative pr-6'>
            <p className='text-body-bold'>Success</p>
            <p className='text-body whitespace-pre-line'>{alert.message}</p>
            <button
              onClick={closeAlert}
              className='flex items-center justify-center w-5 h-5 absolute right-0 top-0 cursor-pointer hover:opacity-70 transition-opacity'
            >
              <img src={cross} alt='Close notification'/>
            </button>
          </div>
        </motion.div>
      )}
    </AnimatePresence>
  );
};

export default Alert;
