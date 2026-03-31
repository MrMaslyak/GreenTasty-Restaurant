import { useState } from 'react';
import date from '../icons/date.svg';
import location from '../icons/location.svg';
import time from '../icons/time.svg';
import guests from '../icons/guests.svg';
import { formatDateDisplay, formatTimeSlot } from "../../bookTablePage/formatTimeSlot";
import FeedbackModal from './FeedbackModal';
import useReservationActions from "../useReservationActions";
import CustomerReservationModal from "../../bookTablePage/CustomerReservationModal";
import ListLoader from "../../menuPage/ListLoader";
import emptyList from "./emptyList.png";
import { Link } from "react-router-dom";
import { useReservations } from "../api";
import GreenHeaderPageTemplate from "../GreenHeaderPageTemplate";

const STATUS_MAP = {
  'RESERVED': 'Reserved',
  'IN_PROGRESS': 'In Progress',
  'SERVICE_PROVIDED': 'Service Provided',
  'FINISHED': 'Finished',
  'CANCELED': 'Canceled',
};

const STATUS_STYLES = {
  'Reserved': 'bg-orange-100',
  'In Progress': 'bg-blue-100',
  'Finished': 'bg-green-100',
  'Service Provided': 'bg-green-100',
  'Canceled': 'bg-red-100',
};

const formatStatus = (raw) => STATUS_MAP[raw] || raw;

const CustomerReservationsPage = () => {
  const [feedbackModal, setFeedbackModal] = useState(null);
  const { editingReservation, handleCancel, handleEdit, closeEdit } = useReservationActions();

  const { data, isLoading, isError } = useReservations();

  const [reservationId, setReservationId] = useState(null);
  const [waiterId, setWaiterId] = useState(null);

  if (isLoading) {
    return (
      <GreenHeaderPageTemplate>
        <div className='w-full flex-1 flex items-center justify-center mt-10 h-full'>
          <ListLoader/>
        </div>
      </GreenHeaderPageTemplate>
    );
  }

  if (isError) {
    return (
      <GreenHeaderPageTemplate>
        <div className='w-full flex-1 flex items-center justify-center mt-10'>
          <div className='text-center'>
            <h3 className='text-h3 text-red-500'>Oops, something went wrong.</h3>
            <span className='text-body'>Server is taking too long to respond. Please try again later.</span>
          </div>
        </div>
      </GreenHeaderPageTemplate>
    );
  }

  if (!isLoading && !isError && data?.length === 0) {
    return (
      <GreenHeaderPageTemplate>
        <div className='w-full flex-1 flex items-center justify-center mt-10'>
          <div className='flex flex-col gap-10 w-[340px] items-center'>
            <img src={emptyList} alt="Empty List" className='w-[135px] h-[135px]'/>
            <div className='flex flex-col gap-4 w-full'>
              <div className='flex flex-col'>
                <h3 className='text-h3 text-center'>No Reservations</h3>
                <span className='text-body'>Looks like you haven't made any reservations yet.</span>
              </div>
              <Link to='/book'
                    className='w-full text-center bg-green-200 text-button text-neutral-0 rounded-[8px] h-10 px-4 py-2 hover:bg-green-300'>
                Book a Table
              </Link>
            </div>
          </div>
        </div>
      </GreenHeaderPageTemplate>
    );
  }

  return (
    <GreenHeaderPageTemplate>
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
                      <img src={date} alt=""/>
                      <span className='text-body-bold'>{formatDateDisplay(item.date)}</span>
                    </div>
                    <div className='flex items-center w-full gap-2'>
                      <img src={location} alt=""/>
                      <span className='text-body-bold'>{item.locationAddress}</span>
                    </div>
                    <div className='flex items-center w-full gap-2'>
                      <img src={time} alt=""/>
                      <span className='text-body-bold'>{formatTimeSlot(item.timeSlot)}</span>
                    </div>
                    <div className='flex items-center w-full gap-2'>
                      <img src={guests} alt=""/>
                      <span className='text-body-bold'>
                      {item.guestsNumber} Guest{item.guestsNumber === 1 ? '' : 's'}
                    </span>
                    </div>
                  </div>

                  <div
                    className={`flex items-center h-fit justify-center rounded-[8px] px-3 ${STATUS_STYLES[status] || 'bg-neutral-200'}`}>
                    <span className='text-caption'>{status}</span>
                  </div>
                </div>

                <div className='w-full flex gap-4 justify-end'>
                  {status === 'Reserved' && (
                    <div className='flex items-center gap-4'>
                      <button onClick={() => handleCancel(item.reservationId)}
                              className='h-8 border-b border-neutral-900 py-1 text-neutral-900 text-button-light hover:text-green-200 hover:border-green-200'>
                        Cancel
                      </button>
                      <button onClick={() => handleEdit(item)}
                              className='text-button text-green-200 px-3 py-2 border border-green-200 bg-neutral-0 rounded-[8px] w-[103px] hover:bg-green-100'>
                        Edit
                      </button>
                    </div>
                  )}

                  {(status === 'In Progress' || status === 'Service Provided') && (
                    <button
                      onClick={() => {
                        setFeedbackModal({ isEditMode: false });
                        setWaiterId(item.waiterId);
                        setReservationId(item.reservationId);
                      }}
                      className='text-button text-green-200 px-6 py-2 border border-green-200 bg-neutral-0 rounded-[8px] hover:bg-green-100'>
                      Leave Feedback
                    </button>
                  )}

                  {status === 'Finished' && (
                    <button
                      onClick={() => {
                        setFeedbackModal({ isEditMode: true });
                        setReservationId(item.reservationId);
                        setWaiterId(item.waiterId);
                      }}
                      className='text-button text-green-200 px-6 py-2 border border-green-200 bg-neutral-0 rounded-[8px] hover:bg-green-100'>
                      Update Feedback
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
          onClose={() => {
            setFeedbackModal(null);
            setReservationId(null);
            setWaiterId(null);
          }}
          reservationId={reservationId}
          waiterId={waiterId}
        />

        <CustomerReservationModal
          isOpen={!!editingReservation}
          onClose={closeEdit}
          data={editingReservation}
        />
      </>
    </GreenHeaderPageTemplate>
  );
};

export default CustomerReservationsPage;
