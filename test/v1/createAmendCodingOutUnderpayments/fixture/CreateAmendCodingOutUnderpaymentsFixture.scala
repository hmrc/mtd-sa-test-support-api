/*
 * Copyright 2026 HM Revenue & Customs
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package v1.createAmendCodingOutUnderpayments.fixture

import play.api.libs.json.{JsValue, Json}
import v1.createAmendCodingOutUnderpayments.model.request.*
import v1.createAmendCodingOutUnderpayments.model.response.*

object CreateAmendCodingOutUnderpaymentsFixture {

  val taxCodeComponentModel: TaxCodeComponent = TaxCodeComponent(amount = 1999.99, relatedTaxYear = Some("2026-27"))

  val requestBodyModel: CreateAmendCodingOutUnderpaymentsRequestBody = CreateAmendCodingOutUnderpaymentsRequestBody(
    taxCodeComponents = TaxCodeComponents(
      selfAssessmentUnderpayment = Some(List(taxCodeComponentModel)),
      payeUnderpayment = Some(List(taxCodeComponentModel)),
      debt = Some(List(taxCodeComponentModel)),
      inYearAdjustment = Some(taxCodeComponentModel)
    )
  )

  private val componentJson: String = """{ "amount": 1999.99, "relatedTaxYear": "2026-27" }"""

  val mtdRequestBodyJson: JsValue = Json.parse(
    s"""
      |{
      |  "taxCodeComponents": {
      |    "selfAssessmentUnderpayment": [$componentJson],
      |    "payeUnderpayment": [$componentJson],
      |    "debt": [$componentJson],
      |    "inYearAdjustment": $componentJson
      |  }
      |}
    """.stripMargin
  )

  val downstreamResponseJson: JsValue = Json.parse(
    """
      |{
      |  "taxCodeComponents": {
      |    "selfAssessmentUnderpayment": [
      |      { "componentIdentifier": "1234567891", "amount": 1999.99, "relatedTaxYear": "2026-27", "submittedOn": "2027-01-24T14:15:22.544Z" }
      |    ],
      |    "payeUnderpayment": [
      |      { "componentIdentifier": "1234567892", "amount": 1999.99, "relatedTaxYear": "2026-27", "submittedOn": "2027-01-24T14:15:22.544Z" }
      |    ],
      |    "debt": [
      |      { "componentIdentifier": "1234567893", "amount": 1999.99, "relatedTaxYear": "2026-27", "submittedOn": "2027-01-24T14:15:22.544Z" }
      |    ],
      |    "inYearAdjustment": { "componentIdentifier": "1234567894", "amount": 1999.99, "relatedTaxYear": "2026-27", "submittedOn": "2027-01-24T14:15:22.544Z" }
      |  }
      |}
    """.stripMargin
  )

  val responseModel: CreateAmendCodingOutUnderpaymentsResponse = CreateAmendCodingOutUnderpaymentsResponse(
    taxCodeComponents = TaxCodeComponentIds(
      selfAssessmentUnderpayment = Some(List(TaxCodeComponentId(1234567891L))),
      payeUnderpayment = Some(List(TaxCodeComponentId(1234567892L))),
      debt = Some(List(TaxCodeComponentId(1234567893L))),
      inYearAdjustment = Some(TaxCodeComponentId(1234567894L))
    )
  )

  val mtdResponseJson: JsValue = Json.parse(
    """
      |{
      |  "taxCodeComponents": {
      |    "selfAssessmentUnderpayment": [{ "id": 1234567891 }],
      |    "payeUnderpayment": [{ "id": 1234567892 }],
      |    "debt": [{ "id": 1234567893 }],
      |    "inYearAdjustment": { "id": 1234567894 }
      |  }
      |}
    """.stripMargin
  )

}
