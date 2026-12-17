// The tabs and columns of Dhanika's sheet: the one list that the sync, the setup and the app agree on.
// A new column goes in here, and "Dhanika > Set up, or repair" adds it to a sheet that exists.
// Once people use it: add columns, but don't rename or remove one, and don't change what it means.

var DEVICES_ = 'Sync';

// Every tab that syncs. A column's "as" says how a value looks in the sheet; "key" is its name in the app.
// Categories and accounts come first: a transaction names them.
var TABS_ = {
  category: { name: 'Categories', columns: [
    { title: 'Name', key: 'name', as: 'name' },
    { title: 'Type', key: 'kind', as: 'choice', of: ['Expense', 'Income'], or: 'Expense' },
    { title: 'Monthly limit', key: 'limitMinor', as: 'money', empty: true },
    { title: 'Icon', key: 'icon', as: 'text' },
    { title: 'Colour', key: 'color', as: 'colour' },
    { title: 'Order', key: 'place', as: 'number', or: 0 },
    { title: 'Archived', key: 'archived', as: 'flag' },
  ] },
  account: { name: 'Accounts', columns: [
    { title: 'Name', key: 'name', as: 'name' },
    { title: 'Type', key: 'type', as: 'choice', of: ['Cash', 'Bank', 'FixedDeposit', 'RecurringDeposit', 'Investment', 'Card', 'Loan'], or: 'Cash' },
    { title: 'Purpose', key: 'purpose', as: 'text' },
    { title: 'Opening balance', key: 'openingMinor', as: 'money', below: true, or: 0 },
    { title: 'Correction', key: 'adjustMinor', as: 'money', below: true, or: 0 },
    { title: 'Safety net', key: 'inSafetyNet', as: 'flag' },
    { title: 'In net worth', key: 'inNetWorth', as: 'flag', or: true },
    { title: 'Yearly interest %', key: 'rateBasis', as: 'money', empty: true },
    { title: 'Interest paid', key: 'payout', as: 'choice', of: ['AtEnd', 'Daily', 'Monthly', 'EveryTwoMonths', 'Quarterly', 'HalfYearly', 'Yearly'], empty: true },
    { title: 'Start', key: 'startDay', as: 'day', empty: true },
    { title: 'End', key: 'endDay', as: 'day', empty: true },
    { title: 'Paid monthly', key: 'monthlyMinor', as: 'money', empty: true },
    { title: 'Archived', key: 'archived', as: 'flag' },
  ] },
  entry: { name: 'Transactions', columns: [
    { title: 'Date', key: 'day', as: 'day' },
    { title: 'Time', key: 'time', as: 'time', empty: true },
    { title: 'Type', key: 'kind', as: 'choice', of: ['Expense', 'Income', 'Transfer'], or: 'Expense' },
    { title: 'Amount', key: 'amountMinor', as: 'money' },
    { title: 'Category', key: 'category', as: 'ref', to: 'category', empty: true },
    { title: 'Account', key: 'account', as: 'ref', to: 'account' },
    { title: 'To account', key: 'to', as: 'ref', to: 'account', empty: true },
    { title: 'Note', key: 'note', as: 'text' },
    { title: 'Tags', key: 'tags', as: 'tags' },
  ] },
};
var KINDS_ = ['category', 'account', 'entry'];
var OWN_ = [{ title: 'Delete', as: 'flag' }, { title: 'Check', as: 'text' }, { title: 'Edited', as: 'stamp' }, { title: 'ID', as: 'id' }]; // the last two are hidden
var DELETE_ = 4, CHECK_ = 3, EDITED_ = 2, ID_ = 1; // their places, counted from the end
