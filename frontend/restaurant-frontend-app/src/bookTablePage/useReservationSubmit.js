import { useNavigate, useLocation } from "react-router-dom";
import { useAuth } from "../auth/AuthContext";
import { useCreateBooking, useUpdateBooking } from "./api";

const useReservationSubmit = ({ data, guestsCount, selectedSlot, onClose, onSuccessCallback }) => {
  const { isAuthenticated } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();

  const { mutate: createBooking, isPending: isCreating } = useCreateBooking();
  const { mutate: updateBooking, isPending: isUpdating } = useUpdateBooking();

  const isEditMode = !!data?.reservationId;
  const isPending = isCreating || isUpdating;

  const [timeFrom, timeTo] = selectedSlot ? selectedSlot.split('-') : ["", ""];

  const handleSubmit = () => {
    if (isEditMode) {
      updateBooking(
        {
          id: data.reservationId,
          formData: { guestsNumber: guestsCount, timeFrom, timeTo, date: data.date },
        },
        {
          onSuccess: (responseData) => {
            onClose();
            onSuccessCallback?.(responseData);
          },
        }
      );
    } else {
      const formData = {
        locationId: data.locationId,
        tableNumber: data.tableNumber,
        date: data.date,
        guestsNumber: guestsCount,
        timeFrom,
        timeTo,
      };

      if (!isAuthenticated) {
        onClose();
        navigate('/auth/sign-in', {
          state: {
            returnTo: location.pathname,
            openReservationModal: true,
            savedModalData: { ...data, guests: guestsCount, timeSlot: selectedSlot },
          },
        });
        return;
      }

      createBooking(formData, {
        onSuccess: (responseData) => {
          onClose();
          onSuccessCallback?.(responseData);
        },
      });
    }
  };

  return { handleSubmit, isPending, isEditMode, timeFrom, timeTo };
};

export default useReservationSubmit;
