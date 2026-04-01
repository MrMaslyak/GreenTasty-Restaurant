import GreenHeaderPageTemplate from "../GreenHeaderPageTemplate";
import { useUpdateStaticMenu } from "../api";
import SmallLoader from "../SmallLoader";

const AdminMenuPage = () => {
  const { mutate: updateMenu, isPending } = useUpdateStaticMenu();

  return (
    <GreenHeaderPageTemplate>
      <div className='w-full max-w-[1360px] mx-auto mt-10'>
        <button
          className={`w-[200px] h-[40px] text-button text-neutral-0 py-2 px-4 rounded-[8px] flex items-center gap-2
          ${isPending ? 'bg-neutral-400' : 'bg-green-200 hover:bg-green-300'}`}
          disabled={isPending}
          onClick={() => updateMenu()}
        >
          <span className='text-nowrap'>Update Static Menu</span>
          {isPending && <SmallLoader/>}
        </button>
      </div>
    </GreenHeaderPageTemplate>
  );
};

export default AdminMenuPage;
