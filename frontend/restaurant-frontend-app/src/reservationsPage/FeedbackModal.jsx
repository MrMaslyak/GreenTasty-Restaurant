import Modal from "../modal";
import close from "../bookTablePage/icons/close.svg";
import { useState } from "react";
import anonymous from '../locationPage/anonymousAvatar.svg';
import star from './icons/star.svg';
import starFilled from './icons/starFilled.svg';
import starEmpty from './icons/emptyStar.svg';

const FeedbackModal = ({ isOpen, isEditMode, onClose }) => {
  const [isPending, setIsPending] = useState(false);
  const [rating, setRating] = useState(5);
  const [hoverRating, setHoverRating] = useState(0);
  const [feedbackType, setFeedbackType] = useState('SERVICE_QUALITY');

  return (
    <Modal isOpen={isOpen} onClose={onClose}>
      <div className='flex flex-col w-[496px] p-6 gap-[40px]'>
        <div className='flex flex-col w-full'>
          <div className='flex items-center justify-between w-full'>
            <h2 className='text-h2'>{isEditMode ? 'Edit Feedback' : 'Give Feedback'}</h2>
            <button onClick={onClose}>
              <img src={close} alt="Close Button"/>
            </button>
          </div>

          <span className='text-body'>
            Please {isEditMode ? 'update' : 'rate'} your experience below
          </span>
        </div>

        <div className="flex w-full border-b border-neutral-200">
          <button
            onClick={() => setFeedbackType('SERVICE_QUALITY')}
            className={`${feedbackType === 'SERVICE_QUALITY'
              ? 'flex-1 py-2 text-h3 text-green-200 border-b border-green-200 hover:text-green-200'
              : 'flex-1 py-2 text-h3 text-neutral-400 hover:text-green-200'} 
              text-start`}
          >
            Service
          </button>
          <button
            onClick={() => setFeedbackType('CUISINE_EXPERIENCE')}
            className={`${feedbackType === 'CUISINE_EXPERIENCE'
              ? 'flex-1 py-2 text-h3 text-green-200 border-b border-green-200 hover:text-green-200'
              : 'flex-1 py-2 text-h3 text-neutral-400 hover:text-green-200'} 
              text-start`}
          >
            Culinary Experience
          </button>
        </div>

        {feedbackType === 'SERVICE_QUALITY' && (
          <div className='flex items-center w-full gap-4 h-[88px]'>
            <img src={anonymous} alt="Waiter" className='rounded-full w-[88px] h-[88px] object-cover'/>

            <div className='flex flex-col w-full gap-3'>
              <div className='flex flex-col gap-1'>
                <span className='text-body-bold'>Mario Jast</span>
                <span className='text-body'>Waiter</span>
              </div>

              <div className='flex items-center gap-1'>
                <span className='text-body'>4.96</span>
                <img src={star} alt="Star"/>
              </div>
            </div>
          </div>
        )}

        <div className='flex items-center w-full justify-between'>
          <div className='flex items-center gap-4'>
            {Array.from({ length: 5 }).map((_, index) => {
              const starValue = index + 1;
              const filled = starValue <= (hoverRating || rating);
              return (
                <button
                  key={index}
                  type="button"
                  onClick={() => setRating(starValue)}
                  onMouseEnter={() => setHoverRating(starValue)}
                  onMouseLeave={() => setHoverRating(0)}
                >
                  <img src={filled ? starFilled : starEmpty} alt="Star"/>
                </button>
              );
            })}
          </div>

          <div className='flex items-center'>
            <span className='text-body-bold'>{rating}/5 stars</span>
          </div>
        </div>

        <textarea
          className='w-full h-[100px] rounded-[8px] border border-neutral-200 bg-neutral-0 p-4 placeholder:text-body placeholder:text-neutral-400 resize-none focus:outline-none'
          placeholder='Add your comments'
        />

        <button
          type='submit'
          className={`w-full h-[56px] text-button text-neutral-0 py-2 px-4 rounded-[8px] ${isPending ? 'bg-neutral-400' : 'hover:bg-green-300 bg-green-200'}`}
          disabled={isPending}
        >
          {isPending
            ? (isEditMode ? 'Saving...' : 'Making Feedback...')
            : (isEditMode ? 'Save Changes' : 'Submit Feedback')
          }
        </button>
      </div>
    </Modal>
  );
};

export default FeedbackModal;
