import { useState } from 'react';
import date from './icons/date.svg';
import location from './icons/location.svg';
import time from './icons/time.svg';
import guests from './icons/guests.svg';
import { formatDateDisplay, formatTime } from "../bookTablePage/formatTime";
import FeedbackModal from './FeedbackModal';

const STATUS_MAP = {
  'RESERVED': 'Reserved',
  'IN_PROGRESS': 'In Progress',
  'FINISHED': 'Finished',
  'CANCELED': 'Canceled',
};

const STATUS_STYLES = {
  'Reserved': 'bg-orange-100',
  'In Progress': 'bg-blue-100',
  'Finished': 'bg-green-100',
  'Canceled': 'bg-red-100',
};

const formatStatus = (raw) => STATUS_MAP[raw] || raw;

const CustomerReservationsList = ({ data, onCancel, onEdit }) => {
  const [feedbackModal, setFeedbackModal] = useState(null);

  return (
    <>
      <div className='w-full max-w-[1360px] mx-auto mt-10 grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-8'>
        {data.map((item, index) => {
          const status = formatStatus(item.status);

          return (
            <div
              key={item.reservationId}
              className='flex flex-col w-[432px] h-[256px] rounded-[24px] p-6 justify-between bg-neutral-0 shadow-neutral-card opacity-0 animate-fade-in-up'
              style={{ animationDelay: `${index * 150}ms` }}
            >
              <div className='flex w-full justify-between'>
                <div className='flex flex-col gap-2'>
                  <div className='flex items-center w-full gap-2'>
                    <img src={location} alt="" />
                    <span className='text-body-bold'>{formatDateDisplay(item.date)}</span>
                  </div>
                  <div className='flex items-center w-full gap-2'>
                    <img src={date} alt="" />
                    <span className='text-body-bold'>{item.locationAddress}</span>
                  </div>
                  <div className='flex items-center w-full gap-2'>
                    <img src={time} alt="" />
                    <span className='text-body-bold'>{formatTime(item.timeSlot)}</span>
                  </div>
                  <div className='flex items-center w-full gap-2'>
                    <img src={guests} alt="" />
                    <span className='text-body-bold'>
                      {item.guestsNumber} Guest{item.guestsNumber === 1 ? '' : 's'}
                    </span>
                  </div>
                </div>

                <div className={`flex items-center h-fit justify-center rounded-[8px] px-3 ${STATUS_STYLES[status] || 'bg-neutral-200'}`}>
                  <span className='text-caption'>{status}</span>
                </div>
              </div>

              <div className='w-full flex gap-4 justify-end'>
                {status === 'Reserved' && (
                  <div className='flex items-center gap-4'>
                    <button onClick={() => onCancel(item.reservationId)}
                            className='h-8 border-b border-neutral-900 py-1 text-neutral-900 text-button-light hover:text-green-200 hover:border-green-200'>
                      Cancel
                    </button>
                    <button onClick={() => onEdit(item)}
                            className='text-button text-green-200 px-3 py-2 border border-green-200 bg-neutral-0 rounded-[8px] w-[103px] hover:bg-green-100'>
                      Edit
                    </button>
                  </div>
                )}

                {status === 'In Progress' && (
                  <button
                    onClick={() => setFeedbackModal({ isEditMode: false })}
                    className='text-button text-green-200 px-6 py-2 border border-green-200 bg-neutral-0 rounded-[8px] hover:bg-green-100'>
                    Leave Feedback
                  </button>
                )}

                {status === 'Finished' && (
                  <button
                    onClick={() => setFeedbackModal({ isEditMode: true })}
                    className='text-button text-green-200 px-6 py-2 border border-green-200 bg-neutral-0 rounded-[8px] hover:bg-green-100'>
                    Edit Feedback
                  </button>
                )}
              </div>
            </div>
          );
        })}
      </div>

      <FeedbackModal
        isOpen={!!feedbackModal}
        isEditMode={feedbackModal?.isEditMode ?? false}
        onClose={() => setFeedbackModal(null)}
      />
    </>
  );
};

export default CustomerReservationsList;
