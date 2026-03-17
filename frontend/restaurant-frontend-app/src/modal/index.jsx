import { Dialog, DialogPanel, DialogBackdrop } from '@headlessui/react';

const Modal = ({ isOpen, onClose, children }) => {
  return (
    <Dialog open={isOpen} onClose={onClose} className="relative z-50">
      <DialogBackdrop className="fixed inset-0 bg-black/45"/>

      <div className="fixed inset-0 flex items-center justify-center">
        <DialogPanel className="rounded-[24px] bg-neutral-100 shadow-neutral-card">
          {children}
        </DialogPanel>
      </div>
    </Dialog>
  );
};

export default Modal;
