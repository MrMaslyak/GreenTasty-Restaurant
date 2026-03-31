import Modal from "../../modal";
import close from "../../bookTablePage/icons/close.svg";
import { useState, useEffect } from "react";
import star from '../icons/star.svg';
import starFilled from '../icons/starFilled.svg';
import starEmpty from '../icons/emptyStar.svg';
import { useGetFeedback, useLeaveFeedback, useUpdateFeedback, useWaiterDetails } from "../api";
import ListLoader from "../../menuPage/ListLoader";
import { useAlert } from "../../alert/AlertContext";

const FeedbackModal = ({ isOpen, isEditMode, onClose, reservationId, waiterId }) => {
  const [feedbackType, setFeedbackType] = useState('SERVICE_QUALITY');
  const [hoverRating, setHoverRating] = useState(0);

  const [formData, setFormData] = useState({
    SERVICE_QUALITY: { rating: 5, comment: '', id: null },
    CUISINE_EXPERIENCE: { rating: 5, comment: '', id: null }
  });

  const { data: existingFeedbacks, isLoading: isFetching } = useGetFeedback(reservationId, {
    enabled: isEditMode && !!reservationId
  });

  const { data: waiter, isLoading: isWaiterLoading } = useWaiterDetails(waiterId);

  const { mutateAsync: createFeedback, isPending: isCreating } = useLeaveFeedback();
  const { mutateAsync: updateFeedback, isPending: isUpdating } = useUpdateFeedback();

  const isPending = isCreating || isUpdating;

  const { showAlert } = useAlert();

  useEffect(() => {
    if (isEditMode && existingFeedbacks?.length > 0) {
      const newState = {
        SERVICE_QUALITY: { rating: 5, comment: '', id: null },
        CUISINE_EXPERIENCE: { rating: 5, comment: '', id: null }
      };

      existingFeedbacks.forEach(fb => {
        if (fb.type === 'SERVICE_QUALITY' || fb.type === 'CUISINE_EXPERIENCE') {
          newState[fb.type] = {
            rating: fb.rating || 5,
            comment: fb.comment || '',
            id: fb.feedbackId
          };
        }
      });
      setFormData(newState);
    } else if (!isOpen) {
      setFormData({
        SERVICE_QUALITY: { rating: 5, comment: '', id: null },
        CUISINE_EXPERIENCE: { rating: 5, comment: '', id: null }
      });
      setFeedbackType('SERVICE_QUALITY');
    }
  }, [existingFeedbacks, isEditMode, isOpen]);

  const handleRating = (val) => {
    setFormData(prev => ({
      ...prev,
      [feedbackType]: { ...prev[feedbackType], rating: val }
    }));
  };

  const handleComment = (e) => {
    setFormData(prev => ({
      ...prev,
      [feedbackType]: { ...prev[feedbackType], comment: e.target.value }
    }));
  };

  const handleSubmit = async () => {
    try {
      const promises = [];

      if (isEditMode) {
        if (formData.SERVICE_QUALITY.id) {
          promises.push(updateFeedback({
            id: formData.SERVICE_QUALITY.id,
            payload: {
              rate: String(formData.SERVICE_QUALITY.rating),
              comment: formData.SERVICE_QUALITY.comment
            }
          }));
        }

        if (formData.CUISINE_EXPERIENCE.id) {
          promises.push(updateFeedback({
            id: formData.CUISINE_EXPERIENCE.id,
            payload: {
              rate: String(formData.CUISINE_EXPERIENCE.rating),
              comment: formData.CUISINE_EXPERIENCE.comment
            }
          }));
        }
      } else {
        promises.push(createFeedback({
          reservationId,
          comment: formData.SERVICE_QUALITY.comment,
          rate: String(formData.SERVICE_QUALITY.rating),
          feedbackType: 'SERVICE_QUALITY'
        }));

        promises.push(createFeedback({
          reservationId,
          comment: formData.CUISINE_EXPERIENCE.comment,
          rate: String(formData.CUISINE_EXPERIENCE.rating),
          feedbackType: 'CUISINE_EXPERIENCE'
        }));
      }

      await Promise.all(promises);
      showAlert('Feedback has been added successfully.', 'success');
      onClose();
    } catch (error) {
      console.error("Failed to submit feedback", error);
    }
  };

  const currentData = formData[feedbackType];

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
          isWaiterLoading ? (
            <ListLoader />
          ) : (
            <div className='flex w-full gap-4 h-[88px]'>
              <img src={waiter?.imageUrl} alt="Waiter" className='rounded-full w-[88px] h-[88px] object-cover' />
              <div className='flex flex-col w-full gap-3'>
                <div className='flex flex-col gap-1'>
                  <span className='text-body-bold'>{waiter?.fullName}</span>
                  <span className='text-body'>Waiter</span>
                </div>
                {waiter?.rating !== -1 && (
                  <div className='flex items-center gap-1'>
                    <span className='text-body'>{waiter?.rating}</span>
                    <img src={star} alt="Star" />
                  </div>
                )}
              </div>
            </div>
          )
        )}

        {isFetching ? (
          <div className="flex justify-center items-center">
            <ListLoader height='min-h-[140px]'/>
          </div>
        ) : (
          <>
            <div className='flex items-center w-full justify-between'>
              <div className='flex items-center gap-4'>
                {Array.from({ length: 5 }).map((_, index) => {
                  const starValue = index + 1;
                  const filled = starValue <= (hoverRating || currentData.rating);
                  return (
                    <button
                      key={index}
                      type="button"
                      onClick={() => handleRating(starValue)}
                      onMouseEnter={() => setHoverRating(starValue)}
                      onMouseLeave={() => setHoverRating(0)}
                    >
                      <img src={filled ? starFilled : starEmpty} alt="Star"/>
                    </button>
                  );
                })}
              </div>

              <div className='flex items-center'>
                <span className='text-body-bold'>{currentData.rating}/5 stars</span>
              </div>
            </div>

            <textarea
              value={currentData.comment}
              onChange={handleComment}
              className='w-full h-[100px] rounded-[8px] border border-neutral-200 bg-neutral-0 p-4 placeholder:text-body placeholder:text-neutral-400 resize-none focus:outline-none'
              placeholder='Add your comments'
            />
          </>
        )}

        <button
          onClick={handleSubmit}
          disabled={isPending || isFetching}
          className={`w-full h-[56px] text-button text-neutral-0 py-2 px-4 rounded-[8px] ${(isPending || isFetching) ? 'bg-neutral-400' : 'hover:bg-green-300 bg-green-200'}`}
        >
          {isPending
            ? (isEditMode ? 'Saving...' : 'Submitting Feedback...')
            : (isEditMode ? 'Save Changes' : 'Submit Feedback')
          }
        </button>
      </div>
    </Modal>
  );
};

export default FeedbackModal;
