import { useState } from 'react'
import {
  Button,
  Card,
  Col,
  DatePicker,
  Form,
  Input,
  InputNumber,
  Modal,
  Row,
  Select,
  Space,
  Table,
  Tag,
  Typography,
  message,
} from 'antd'
import type { ColumnsType, TablePaginationConfig } from 'antd/es/table'
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query'
import { queryKeys } from '@/lib/queryClient'
import { finanzasService } from '@/services/api'
import type Cuenta from '@/models/api/entities/Cuenta'
import type Movimiento from '@/models/api/entities/Movimiento'
import dayjs from 'dayjs'
import { PlusOutlined, SwapOutlined, WalletOutlined } from '@ant-design/icons'

const { Title, Text } = Typography
const { RangePicker } = DatePicker

export default function FinanzasView() {
  const queryClient = useQueryClient()

  // Estados de paginación y filtro de fecha
  const [params, setParams] = useState<{
    page: number
    size: number
    start?: string
    end?: string
  }>({
    page: 0,
    size: 10,
  })

  // Modales
  const [openCuenta, setOpenCuenta] = useState(false)
  const [openTransferencia, setOpenTransferencia] = useState(false)

  const [formCuenta] = Form.useForm()
  const [formTransferencia] = Form.useForm()

  // Queries
  const { data: cuentas, isLoading: cuentasLoading } = useQuery<Cuenta[]>({
    queryKey: queryKeys.cuentas,
    queryFn: () => finanzasService.getCuentas(),
  })

  const { data: movimientosData, isLoading: movimientosLoading } = useQuery({
    queryKey: [queryKeys.movimientos, params],
    queryFn: () => finanzasService.getMovimientos(params),
  })

  // Mutaciones
  const crearCuentaMutation = useMutation({
    mutationFn: (payload: {
      alias: string
      moneda: string
      saldoBase: number
      tipo: string
    }) => finanzasService.crearCuenta(payload),
    onSuccess: () => {
      message.success('Cuenta bancaria creada con éxito')
      queryClient.invalidateQueries({ queryKey: queryKeys.cuentas })
      setOpenCuenta(false)
      formCuenta.resetFields()
    },
    onError: (err: unknown) => {
      const axiosError = err as { response?: { data?: { message?: string } } }
      message.error(
        axiosError?.response?.data?.message || 'Error al crear la cuenta'
      )
    },
  })

  const realizarTransferenciaMutation = useMutation({
    mutationFn: (payload: {
      cuentaOrigenId: number
      cuentaDestinoId: number
      monto: number
      descripcion?: string
    }) => finanzasService.realizarTransferencia(payload),
    onSuccess: () => {
      message.success('Transferencia realizada con éxito')
      queryClient.invalidateQueries({ queryKey: queryKeys.cuentas })
      queryClient.invalidateQueries({ queryKey: [queryKeys.movimientos] })
      setOpenTransferencia(false)
      formTransferencia.resetFields()
    },
    onError: (err: unknown) => {
      const axiosError = err as { response?: { data?: { message?: string } } }
      message.error(
        axiosError?.response?.data?.message ||
          'Error al realizar la transferencia'
      )
    },
  })

  // Manejo de eventos
  const handleTableChange = (pagination: TablePaginationConfig) => {
    setParams((prev) => ({
      ...prev,
      page: (pagination.current ?? 1) - 1,
      size: pagination.pageSize ?? prev.size,
    }))
  }

  const handleDateFilter = (dates: unknown) => {
    const range = dates as [dayjs.Dayjs, dayjs.Dayjs] | null
    if (range) {
      setParams((prev) => ({
        ...prev,
        page: 0,
        start: range[0].startOf('day').toISOString(),
        end: range[1].endOf('day').toISOString(),
      }))
    } else {
      setParams((prev) => {
        const next = { ...prev, page: 0 }
        delete next.start
        delete next.end
        return next
      })
    }
  }

  const handleCrearCuenta = async () => {
    try {
      const values = await formCuenta.validateFields()
      await crearCuentaMutation.mutateAsync({
        alias: values.alias,
        tipo: values.tipo,
        moneda: values.moneda,
        saldoBase: values.saldoBase || 0,
      })
    } catch (err) {
      console.error(err)
    }
  }

  const handleRealizarTransferencia = async () => {
    try {
      const values = await formTransferencia.validateFields()
      await realizarTransferenciaMutation.mutateAsync({
        cuentaOrigenId: values.cuentaOrigenId,
        cuentaDestinoId: values.cuentaDestinoId,
        monto: values.monto,
        descripcion: values.descripcion,
      })
    } catch (err) {
      console.error(err)
    }
  }

  // Columnas para la tabla de movimientos
  const columns: ColumnsType<Movimiento> = [
    {
      title: 'Fecha',
      dataIndex: 'fecha',
      key: 'fecha',
      align: 'center',
      render: (fecha) => dayjs(fecha).format('DD/MM/YYYY hh:mm A'),
    },
    {
      title: 'Cuenta',
      dataIndex: ['cuenta', 'alias'],
      key: 'cuenta',
      align: 'center',
    },
    {
      title: 'Categoría',
      dataIndex: ['categoria', 'nombre'],
      key: 'categoria',
      align: 'center',
      render: (nombre, record) => {
        const color = record.categoria.tipo === 'INGRESO' ? 'green' : 'volcano'
        return <Tag color={color}>{nombre}</Tag>
      },
    },
    {
      title: 'Descripción',
      dataIndex: 'descripcion',
      key: 'descripcion',
      align: 'left',
    },
    {
      title: 'Monto',
      dataIndex: 'monto',
      key: 'monto',
      align: 'right',
      render: (monto, record) => {
        const esIngreso = record.categoria.tipo === 'INGRESO'
        const color = esIngreso
          ? 'text-green-600 font-semibold'
          : 'text-red-500'
        const prefijo = esIngreso ? '+' : ''
        return (
          <span className={color}>
            {prefijo}
            {monto.toLocaleString('es-SV', {
              style: 'currency',
              currency: record.cuenta.moneda,
            })}
          </span>
        )
      },
    },
  ]

  // Monedas soportadas por las tasas de conversión simuladas
  const monedas = [
    { label: 'Dólar Estadounidense (USD)', value: 'USD' },
    { label: 'Euro (EUR)', value: 'EUR' },
    { label: 'Colón Salvadoreño (SVC)', value: 'SVC' },
  ]

  return (
    <div className="space-y-6 p-4">
      {/* Cabecera */}
      <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-center">
        <div>
          <Title level={2} className="m-0! font-bold text-gray-800">
            Gestión Financiera Multimoneda
          </Title>
          <Text className="text-gray-500">
            Administra tus cuentas bancarias, transfiere saldos y monitorea tus
            transacciones.
          </Text>
        </div>
        <Space size="middle">
          <Button
            type="primary"
            icon={<PlusOutlined />}
            onClick={() => setOpenCuenta(true)}
            className="font-bold!"
          >
            Nueva Cuenta
          </Button>
          <Button
            icon={<SwapOutlined />}
            onClick={() => setOpenTransferencia(true)}
            className="border-blue-500! font-bold text-blue-500!"
          >
            Transferir Saldo
          </Button>
        </Space>
      </div>

      {/* Cuentas Bancarias */}
      <div>
        <Title level={4} className="mb-3! font-semibold text-gray-700">
          Mis Cuentas Bancarias
        </Title>
        {cuentasLoading ? (
          <div className="text-gray-500">Cargando cuentas...</div>
        ) : (cuentas || []).length === 0 ? (
          <Card className="text-center text-gray-500">
            Aún no has registrado ninguna cuenta bancaria. ¡Crea una nueva
            cuenta para empezar!
          </Card>
        ) : (
          <Row gutter={[16, 16]}>
            {(cuentas || []).map((cuenta) => (
              <Col xs={24} sm={12} lg={8} key={cuenta.id}>
                <Card
                  hoverable
                  className="relative overflow-hidden border-none shadow-sm transition-shadow hover:shadow-md"
                  styles={{ body: { padding: '20px' } }}
                >
                  <div className="absolute top-0 right-0 -mt-6 -mr-6 flex size-24 items-center justify-center rounded-full bg-blue-50 opacity-50">
                    <WalletOutlined className="text-3xl text-blue-400" />
                  </div>
                  <div className="flex flex-col space-y-2">
                    <Text className="text-xs font-semibold tracking-wider text-gray-400 uppercase">
                      {cuenta.tipo}
                    </Text>
                    <Text className="text-lg font-bold text-gray-800" ellipsis>
                      {cuenta.alias}
                    </Text>
                    <Title
                      level={3}
                      className="m-0! font-extrabold text-blue-600"
                    >
                      {cuenta.saldoBase.toLocaleString('es-SV', {
                        style: 'currency',
                        currency: cuenta.moneda,
                      })}
                    </Title>
                    <Tag className="w-fit border-none bg-blue-50 px-2 py-0.5 text-blue-600">
                      {cuenta.moneda}
                    </Tag>
                  </div>
                </Card>
              </Col>
            ))}
          </Row>
        )}
      </div>

      {/* Historial de Movimientos */}
      <div>
        <div className="mb-4 flex flex-col justify-between gap-4 md:flex-row md:items-center">
          <Title level={4} className="m-0! font-semibold text-gray-700">
            Historial de Movimientos
          </Title>
          <div className="flex flex-wrap items-center gap-2">
            <Text className="text-xs text-gray-500 uppercase">
              Filtrar Fecha:
            </Text>
            <RangePicker onChange={handleDateFilter} format="DD/MM/YYYY" />
          </div>
        </div>

        <Table<Movimiento>
          columns={columns}
          dataSource={movimientosData?.data}
          loading={movimientosLoading}
          rowKey="id"
          pagination={{
            current: (movimientosData?.pagination.page ?? 0) + 1,
            pageSize: movimientosData?.pagination.pageSize ?? 10,
            total: movimientosData?.pagination.total ?? 0,
            showSizeChanger: true,
            position: ['bottomCenter'],
          }}
          onChange={handleTableChange}
          className="overflow-hidden rounded-lg bg-white shadow-sm"
        />
      </div>

      {/* Modal Nueva Cuenta */}
      <Modal
        title="Crear Nueva Cuenta Bancaria"
        open={openCuenta}
        onOk={handleCrearCuenta}
        onCancel={() => setOpenCuenta(false)}
        okText="Crear Cuenta"
        cancelText="Cancelar"
        confirmLoading={crearCuentaMutation.isPending}
        destroyOnClose
      >
        <Form form={formCuenta} layout="vertical" className="mt-4">
          <Form.Item
            name="alias"
            label="Alias de la Cuenta"
            rules={[
              {
                required: true,
                message: 'Ingresa un alias para identificar la cuenta',
              },
            ]}
          >
            <Input placeholder="Ej. Ahorros Principal, Cuenta Sueldo" />
          </Form.Item>

          <Row gutter={16}>
            <Col span={12}>
              <Form.Item
                name="tipo"
                label="Tipo de Cuenta"
                initialValue="AHORRO"
                rules={[{ required: true }]}
              >
                <Select>
                  <Select.Option value="AHORRO">Ahorro</Select.Option>
                  <Select.Option value="CORRIENTE">Corriente</Select.Option>
                </Select>
              </Form.Item>
            </Col>
            <Col span={12}>
              <Form.Item
                name="moneda"
                label="Moneda"
                initialValue="USD"
                rules={[{ required: true }]}
              >
                <Select options={monedas} />
              </Form.Item>
            </Col>
          </Row>

          <Form.Item
            name="saldoBase"
            label="Saldo Inicial"
            initialValue={0}
            rules={[
              { required: true, message: 'Ingresa el saldo inicial' },
              {
                type: 'number',
                min: 0,
                message: 'El saldo inicial no puede ser negativo',
              },
            ]}
          >
            <InputNumber
              style={{ width: '100%' }}
              formatter={(value) =>
                `$ ${value}`.replace(/\B(?=(\d{3})+(?!\d))/g, ',')
              }
              parser={(value) => value!.replace(/\$\s?|(,*)/g, '')}
            />
          </Form.Item>
        </Form>
      </Modal>

      {/* Modal Transferencia */}
      <Modal
        title="Realizar Transferencia de Saldo"
        open={openTransferencia}
        onOk={handleRealizarTransferencia}
        onCancel={() => setOpenTransferencia(false)}
        okText="Transferir"
        cancelText="Cancelar"
        confirmLoading={realizarTransferenciaMutation.isPending}
        destroyOnClose
      >
        <Form form={formTransferencia} layout="vertical" className="mt-4">
          <Form.Item
            name="cuentaOrigenId"
            label="Cuenta de Origen"
            rules={[
              { required: true, message: 'Selecciona la cuenta de origen' },
            ]}
          >
            <Select placeholder="Selecciona la cuenta origen">
              {(cuentas || []).map((c) => (
                <Select.Option key={c.id} value={c.id}>
                  {c.alias} ({c.moneda} - Saldo: {c.saldoBase.toLocaleString()})
                </Select.Option>
              ))}
            </Select>
          </Form.Item>

          <Form.Item
            name="cuentaDestinoId"
            label="Cuenta de Destino"
            rules={[
              { required: true, message: 'Selecciona la cuenta de destino' },
            ]}
          >
            <Select placeholder="Selecciona la cuenta destino">
              {(cuentas || []).map((c) => (
                <Select.Option key={c.id} value={c.id}>
                  {c.alias} ({c.moneda} - Saldo: {c.saldoBase.toLocaleString()})
                </Select.Option>
              ))}
            </Select>
          </Form.Item>

          <Form.Item
            name="monto"
            label="Monto a Transferir"
            rules={[
              { required: true, message: 'Ingresa el monto a transferir' },
              {
                type: 'number',
                min: 0.01,
                message: 'El monto debe ser mayor a cero',
              },
            ]}
          >
            <InputNumber
              style={{ width: '100%' }}
              formatter={(value) =>
                `$ ${value}`.replace(/\B(?=(\d{3})+(?!\d))/g, ',')
              }
              parser={(value) => value!.replace(/\$\s?|(,*)/g, '')}
            />
          </Form.Item>

          <Form.Item name="descripcion" label="Descripción (Opcional)">
            <Input placeholder="Ej. Pago de almuerzo, Reembolso" />
          </Form.Item>

          <Card className="border-none bg-blue-50 p-1 text-xs text-blue-600">
            <Text strong className="text-blue-600">
              Nota sobre conversión de moneda:
            </Text>
            <br />
            Si la cuenta de origen y de destino tienen diferentes monedas, el
            sistema aplicará automáticamente la tasa de conversión simulada
            correspondiente.
          </Card>
        </Form>
      </Modal>
    </div>
  )
}
