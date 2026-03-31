import Modal from "../../modal";
import close from '../../bookTablePage/icons/close.svg';
import { useState, useEffect } from "react";
import DropDownSelect from "../../bookTablePage/inputs/DropDownSelect";
import CustomerCheckbox from "./CustomerCheckbox";
import GuestsInput from "../../bookTablePage/inputs/GuestsInput";
import TimeSelectInput from "../../bookTablePage/inputs/TimeSelectInput";
import { getAvailableTables, useSelectOptions, useUpdateBooking } from "../../bookTablePage/api";
import { useQuery } from "@tanstack/react-query";
import { useAlert } from "../../alert/AlertContext";
import { useCreateWaiterReservation } from "../api";

const WaiterReservationModal = ({ isOpen, onClose, date, editData }) => {
  const isEditMode = !!editData;

  const [capacityChanged, setCapacityChanged] = useState(false);

  const [formData, setFormData] = useState({
    clientType: "WAITER",
    customerId: null,
    date: date || "",
    guestsNumber: 1,
    locationId: null,
    tableNumber: null,
    timeFrom: "",
    timeTo: ""
  });

  const { showAlert } = useAlert();
  const { mutate: createReservation, isPending } = useCreateWaiterReservation();
  const { mutate: updateReservation, isPending: isUpdating } = useUpdateBooking();

  const [openDropdown, setOpenDropdown] = useState(null);

  const { data: locations, isLoading: isLocationsLoading } = useSelectOptions();

  const now = new Date();
  let hours = now.getHours();
  let minutes = now.getMinutes();

  minutes = Math.ceil(minutes / 15) * 15;

  if (minutes === 60) {
    minutes = 0;
    hours = (hours + 1) % 24;
  }

  const currentTime = `${String(hours).padStart(2, '0')}:${String(minutes).padStart(2, '0')}`;

  const { data: availableTables, isLoading: isTablesLoading } = useQuery({
    queryKey: ['availableTables', { locationId: formData.locationId, date: formData.date, time: currentTime }],
    queryFn: () => getAvailableTables({ locationId: formData.locationId, date: formData.date, time: currentTime }),
    enabled: !!formData.locationId && !!formData.date,
  });

  let tableOptions = availableTables?.map(table => ({
    id: table.tableNumber,
    label: `Table ${table.tableNumber}`,
    capacity: table.capacity,
    availableSlots: [...table.availableSlots]
  })) || [];

  if (isEditMode && editData) {
    const currentSlot = `${editData.timeFrom}-${editData.timeTo}`;
    const existingTableIndex = tableOptions.findIndex(t => t.id === editData.tableNumber);

    if (existingTableIndex === -1) {
      tableOptions.push({
        id: editData.tableNumber,
        label: `Table ${editData.tableNumber}`,
        capacity: editData.capacity || 5,
        availableSlots: editData.availableSlots || [currentSlot]
      });
    } else if (!tableOptions[existingTableIndex].availableSlots.includes(currentSlot)) {
      tableOptions[existingTableIndex].availableSlots.push(currentSlot);
      tableOptions[existingTableIndex].availableSlots.sort();
    }
  }

  const selectedTableObj = tableOptions.find(t => t.id === formData.tableNumber);

  const availableSlots = selectedTableObj?.availableSlots || [];
  const maxCapacity = selectedTableObj?.capacity || 5;
  const availableFromTimes = availableSlots.map(slot => slot.split('-')[0]);

  useEffect(() => {
    if (editData) {
      setFormData({
        clientType: "WAITER",
        customerId: null,
        date: editData.date,
        guestsNumber: editData.guests,
        locationId: editData.locationId,
        tableNumber: editData.tableNumber,
        timeFrom: editData.timeFrom,
        timeTo: editData.timeTo
      });
    } else if (isOpen) {
      setFormData({
        clientType: "WAITER",
        customerId: null,
        date: date || "",
        guestsNumber: 1,
        locationId: null,
        tableNumber: "",
        timeFrom: "",
        timeTo: ""
      });
    }
  }, [editData, isOpen, date]);

  const handleChange = (field, value) => {
    setFormData(prev => {
      const updatedData = { ...prev, [field]: value };

      if (field === 'locationId' || field === 'date') {
        updatedData.tableNumber = "";
        updatedData.timeFrom = "";
        updatedData.timeTo = "";
        setCapacityChanged(false);
      }

      return updatedData;
    });
  };

  const handleTimeChange = (newTimeFrom) => {
    const fullSlot = availableSlots.find(slot => slot.startsWith(newTimeFrom));
    if (fullSlot) {
      const [from, to] = fullSlot.split('-');
      setFormData(prev => ({ ...prev, timeFrom: from, timeTo: to }));
    }
  };

  const toggleDropdown = (dropdownName) => {
    setOpenDropdown(prev => prev === dropdownName ? null : dropdownName);
  };

  const handleClose = () => {
    setFormData({
      clientType: "WAITER",
      customerId: null,
      date: date || "",
      guestsNumber: 1,
      locationId: null,
      tableNumber: "",
      timeFrom: "",
      timeTo: ""
    });
    setOpenDropdown(null);
    setCapacityChanged(false);
    onClose();
  };

  const handleSubmit = () => {
    if (isEditMode) {
      const updatePayload = {
        tableNumber: String(formData.tableNumber),
        timeFrom: formData.timeFrom,
        timeTo: formData.timeTo,
        locationId: formData.locationId,
        guestsNumber: formData.guestsNumber,
        date: formData.date
      };

      updateReservation({
        id: editData.reservationId,
        formData: updatePayload,
      }, {
        onSuccess: () => {
          handleClose();
          showAlert('Reservation has been updated successfully.', 'success');
        },
        onError: (error) => console.error('Failed:', error)
      });

    } else {
      createReservation(formData, {
        onSuccess: () => {
          handleClose();
          showAlert('New Reservation has been created successfully.', 'success');
        },
        onError: (error) => console.error('Failed:', error)
      });
    }
  };

  const isTableDisabled = !formData.locationId;
  const isGuestsDisabled = !formData.tableNumber;
  const isTimeDisabled = !formData.tableNumber;

  const isSubmitDisabled = isPending || isTimeDisabled || !formData.timeFrom || (formData.clientType === 'CUSTOMER' && !formData.customerId);

  return (
    <Modal isOpen={isOpen} onClose={handleClose}>
      <div className='flex flex-col w-[496px] p-6 gap-[40px]'>
        <div className='flex items-center justify-between w-full'>
          <h2 className='text-h2'>{isEditMode ? 'Edit Reservation' : 'New Reservation'}</h2>
          <button onClick={onClose}>
            <img src={close} alt="Close Button"/>
          </button>
        </div>

        <div className='flex flex-col w-full gap-8'>

          {!isEditMode && (
            <>
              <DropDownSelect
                options={locations}
                isLoading={isLocationsLoading}
                isForm={true}
                value={formData.locationId}
                onChange={(val) => handleChange('locationId', val)}
                isOpen={openDropdown === 'location'}
                onToggle={() => toggleDropdown('location')}
              />

              <CustomerCheckbox
                clientType={formData.clientType}
                onClientTypeChange={(type) => handleChange('clientType', type)}
                customerId={formData.customerId}
                onCustomerSelect={(email) => handleChange('customerId', email)}
              />
            </>
          )}

          <div className={isTableDisabled ? 'opacity-50 pointer-events-none' : ''}>
            <DropDownSelect
              notShowLocationIcon={true}
              isForm={true}
              options={tableOptions}
              value={formData.tableNumber}
              onChange={(val) => {
                handleChange('tableNumber', val);

                const selectedTable = tableOptions.find(t => t.id === val);
                const newMaxCapacity = selectedTable?.capacity || 5;

                if (formData.guestsNumber > newMaxCapacity) {
                  handleChange('guestsNumber', newMaxCapacity);
                  setCapacityChanged(true);
                } else {
                  setCapacityChanged(false);
                }
              }}
              isOpen={openDropdown === 'table'}
              onToggle={() => toggleDropdown('table')}
            />
          </div>

          <div className={`${isGuestsDisabled ? 'opacity-50 pointer-events-none' : ''} flex flex-col w-full gap-2`}>
            {capacityChanged && (
              <div className='flex flex-col w-full'>
                <span className='text-body'>
                  The guest count has been adjusted to match the maximum capacity of Table {formData.tableNumber} that can fit
                  <span className='text-body-bold'> {maxCapacity} guests</span>.
                </span>
              </div>
            )}

            <GuestsInput
              value={formData.guestsNumber}
              onChange={(val) => handleChange('guestsNumber', val > maxCapacity ? maxCapacity : val)}
              isForm={true}
            />
          </div>

          <div className={`flex flex-col w-full gap-4 ${isTimeDisabled ? 'opacity-50 pointer-events-none' : ''}`}>
            <div className='flex flex-col w-full'>
              <h3 className='text-h3'>Time</h3>
              <span className='text-body'>Please choose your preferred time from the dropdowns below</span>
            </div>

            <div className='flex w-full gap-4'>
              <div className='flex flex-col w-full gap-1'>
                <span className='text-body-bold'>From</span>
                <TimeSelectInput
                  value={formData.timeFrom}
                  onChange={handleTimeChange}
                  isOpen={openDropdown === 'time'}
                  onToggle={() => toggleDropdown('time')}
                  availableTimeSlots={availableFromTimes}
                  isForm={true}
                  isWorkable={true}
                />
              </div>

              <div className='flex flex-col w-full gap-1'>
                <span className='text-body-bold'>To</span>
                <TimeSelectInput
                  value={formData.timeTo}
                  isOpen={false}
                  isForm={true}
                />
              </div>
            </div>
          </div>

        </div>

        <button
          className={`w-full h-[56px] text-button text-neutral-0 py-2 px-4 rounded-[8px] ${
            isSubmitDisabled ? 'bg-neutral-400 cursor-not-allowed' : 'bg-green-200 hover:bg-green-300'
          }`}
          disabled={isSubmitDisabled}
          onClick={handleSubmit}
        >
          {isPending
            ? (isEditMode ? 'Saving...' : 'Making Reservation...')
            : (isEditMode ? 'Save Changes' : 'Make a Reservation')
          }
        </button>
      </div>
    </Modal>
  );
};

export default WaiterReservationModal;
